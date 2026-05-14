package com.kanzati.prescriptioneye.data.repository

import android.util.Log
import com.kanzati.prescriptioneye.data.db.DrugDao
import com.kanzati.prescriptioneye.data.db.DrugDatabaseSeeder
import com.kanzati.prescriptioneye.data.db.DrugEntity
import com.kanzati.prescriptioneye.domain.model.DrugVerificationResult
import com.kanzati.prescriptioneye.domain.repository.DrugRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.Normalizer
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "DrugRepository"

@Singleton
class DrugRepositoryImpl @Inject constructor(
    private val dao: DrugDao
) : DrugRepository {

    // Ensures seeding runs exactly once and all callers wait for it.
    private val seedMutex = Mutex()
    private var seeded = false

    private suspend fun ensureSeeded() {
        if (seeded) return
        seedMutex.withLock {
            if (seeded) return
            Log.d(TAG, "Starting DB seed…")
            DrugDatabaseSeeder.seed(dao)
            seeded = true
            Log.d(TAG, "DB seed complete — ${dao.count()} drugs.")
        }
    }

    /** Strips ®/™ symbols and folds accented letters to ASCII so "DOMPÉRIDONE BIOGARAN®" matches "DOMPERIDONE BIOGARAN". */
    private fun normalize(name: String): String {
        val noSymbols = name.replace(Regex("[®™©]"), "").trim()
        val decomposed = Normalizer.normalize(noSymbols, Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }

    /** Generic pharmaceutical terms that appear in verbose LLM output but never in drug names. */
    private val STOP_WORDS = setOf(
        "ear", "eye", "drops", "drop", "solution", "tablet", "tablets",
        "capsule", "capsules", "injection", "syrup", "cream", "gel",
        "patch", "spray", "powder", "suspension", "ointment", "lotion",
        "otico", "optic", "oral", "topical", "nasal", "for", "with",
        "in", "and", "the", "mg", "ml", "mcg", "ug", "g", "x"
    )

    /** Split a name into meaningful tokens, discarding stop-words and very short tokens. */
    private fun meaningfulTokens(name: String): List<String> =
        name.lowercase()
            .split(Regex("[\\s,/()]+"))
            .filter { it.length >= 4 && it !in STOP_WORDS }

    /**
     * Strips numeric dose/strength suffixes before similarity comparison.
     *
     * "TAVANIC 500MG"  → "tavanic"
     * "AMOXIL 250MG/5ML" → "amoxil"
     * "CETRAXAL OTICO" → "cetraxal otico"   (no suffix → unchanged)
     *
     * This prevents the dose part from diluting bigram overlap when comparing
     * brand names that differ only by a few characters.
     */
    private val DOSE_SUFFIX_RE = Regex(
        """\s+\d[\d./]*\s*(mg|ml|mcg|ug|g|iu|mmol|%|units?|cp|tabs?|caps?)\b.*$""",
        RegexOption.IGNORE_CASE
    )

    private fun normalizeForSimilarity(name: String): String =
        name.lowercase().replace(DOSE_SUFFIX_RE, "").trim()

    override suspend fun verifyDrug(drugName: String): DrugVerificationResult {
        ensureSeeded()

        val trimmed = normalize(drugName)
        Log.d(TAG, "verifyDrug('$trimmed') — DB has ${dao.count()} entries")

        // 1. Exact Arabic match
        dao.findByArabicName(trimmed)?.let {
            Log.d(TAG, "  → exact Arabic match: ${it.nameArabic}")
            return buildResult(it)
        }

        // 2. Exact English match
        dao.findByEnglishName(trimmed)?.let {
            Log.d(TAG, "  → exact English match: ${it.nameEnglish}")
            return buildResult(it)
        }

        // 3. Partial Arabic fuzzy match
        val arabicPartials = dao.searchByArabicName(trimmed)
        Log.d(TAG, "  → Arabic partial hits: ${arabicPartials.map { it.nameArabic }}")

        // 4. Partial English fuzzy match
        val englishPartials = dao.searchByEnglishName(trimmed)
        Log.d(TAG, "  → English partial hits: ${englishPartials.map { it.nameEnglish }}")

        // Merge both sets of candidates (deduplicated by English name)
        val allCandidates = (arabicPartials + englishPartials)
            .distinctBy { it.nameEnglish.lowercase() }

        if (allCandidates.isNotEmpty()) {
            return pickBest(trimmed, allCandidates)
        }

        // 5. Token-based fuzzy fallback — handles verbose LLM output like
        //    "Cetraxal otico ear drops in solution" → token "cetraxal" → "CETRAXAL OTICO"
        val tokens = meaningfulTokens(trimmed)
        Log.d(TAG, "  → token fallback, tokens: $tokens")
        val tokenCandidates = tokens
            .flatMap { token -> dao.searchByArabicName(token) + dao.searchByEnglishName(token) }
            .distinctBy { it.nameEnglish.lowercase() }

        if (tokenCandidates.isNotEmpty()) {
            Log.d(TAG, "  → fuzzy token hits: ${tokenCandidates.map { it.nameEnglish }}")
            return pickBest(trimmed, tokenCandidates)
        }

        // 6. Prefix fallback — try 4-char prefixes of each token
        //    Catches single-word names with minor spelling variants: "TAVRIC" → "TAVR%" → "TAVRICIN"
        val prefixCandidates = tokens
            .filter { it.length >= 4 }
            .flatMap { token -> dao.searchByEnglishPrefix(token.take(4)) }
            .distinctBy { it.nameEnglish.lowercase() }

        if (prefixCandidates.isNotEmpty()) {
            Log.d(TAG, "  → prefix hits: ${prefixCandidates.map { it.nameEnglish }}")
            return pickBest(trimmed, prefixCandidates)
        }

        // 7. Similarity fallback — Dice-coefficient ranking over all names.
        //    Both sides are dose-stripped so "TAVANIC 500MG" compares as "tavanic"
        //    against the query "taviric", giving score ≈ 0.50 instead of 0.33.
        Log.d(TAG, "  → similarity fallback for '$trimmed'")
        val queryNorm = normalizeForSimilarity(trimmed)
        val bestName = dao.getAllEnglishNames()
            .asSequence()
            .map { name -> name to dice(queryNorm, normalizeForSimilarity(name)) }
            .filter { (_, score) -> score > 0.18 }
            .maxByOrNull { (_, score) -> score }
            ?.also { (name, score) ->
                Log.d(TAG, "  → similarity best: $name (score=${"%.2f".format(score)})")
            }
            ?.first

        if (bestName != null) {
            dao.findByEnglishName(bestName)?.let { return buildResult(it) }
        }

        Log.w(TAG, "  → NOT FOUND: '$trimmed'")
        return DrugVerificationResult.NotFound(queriedName = trimmed)
    }

    /**
     * Picks the single best candidate by Dice similarity and returns its full result directly.
     */
    private suspend fun pickBest(query: String, candidates: List<DrugEntity>): DrugVerificationResult {
        val queryNorm = normalizeForSimilarity(query)
        val best = candidates.maxByOrNull { entity ->
            dice(queryNorm, normalizeForSimilarity(entity.nameEnglish))
        } ?: candidates.first()
        Log.d(TAG, "  → auto-selected best: ${best.nameEnglish}")
        return buildResult(best)
    }

    /**
     * Sørensen–Dice coefficient on character bigrams.
     *
     * Score = 2 * |bigrams(a) ∩ bigrams(b)| / (|bigrams(a)| + |bigrams(b)|)
     *
     * Returns values in [0, 1].  A score above 0.20 is considered a plausible
     * near-match for drug names (handles up to ~3 character differences).
     *
     * Examples:
     *  dice("tavric",  "tavricin") ≈ 0.71
     *  dice("motilum", "motilium") ≈ 0.86
     *  dice("amoxil",  "amoxicillin") ≈ 0.44
     *  dice("tavric",  "panadol")  ≈ 0.00
     */
    private fun dice(a: String, b: String): Double {
        if (a.length < 2 || b.length < 2) return if (a == b) 1.0 else 0.0
        val aBigrams = a.zipWithNext().toHashSet()
        val bBigrams = b.zipWithNext().toHashSet()
        val intersection = aBigrams.count { it in bBigrams }
        return 2.0 * intersection / (aBigrams.size + bBigrams.size)
    }

    private suspend fun buildResult(drug: DrugEntity): DrugVerificationResult {
        val hasInteractions = drug.interactions.isNotBlank()

        return if (hasInteractions) {
            DrugVerificationResult.Warning(
                drugNameArabic = drug.nameArabic,
                warningArabic = drug.warningArabic.ifBlank {
                    "تنبيه: هذا الدواء قد يتفاعل مع أدوية أخرى. استشر طبيبك."
                },
                interactingWith = drug.interactions.split(",").map { it.trim() }.filter { it.isNotBlank() },
                drugNameEnglish = drug.nameEnglish,
                registrationNumber = drug.registrationNumber,
                strength = drug.strength,
                presentation = drug.presentation,
                form = drug.form,
                agent = drug.agent,
                manufacturer = drug.manufacturer,
                country = drug.country,
                responsiblePartyName = drug.responsiblePartyName,
                responsiblePartyCountry = drug.responsiblePartyCountry
            )
        } else {
            DrugVerificationResult.Verified(
                drugNameArabic = drug.nameArabic,
                category = drug.category,
                standardDosage = drug.standardDosage,
                usageArabic = drug.usageArabic,
                drugNameEnglish = drug.nameEnglish,
                registrationNumber = drug.registrationNumber,
                strength = drug.strength,
                presentation = drug.presentation,
                form = drug.form,
                agent = drug.agent,
                manufacturer = drug.manufacturer,
                country = drug.country,
                responsiblePartyName = drug.responsiblePartyName,
                responsiblePartyCountry = drug.responsiblePartyCountry
            )
        }
    }
}
