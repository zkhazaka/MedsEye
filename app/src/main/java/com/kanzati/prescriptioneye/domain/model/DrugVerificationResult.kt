package com.kanzati.prescriptioneye.domain.model

/**
 * Result of the local [verifyDrugSafety] function call.
 *
 * Possible outcomes:
 *  - [Verified]   – drug found in DB, no interaction concerns
 *  - [Warning]    – drug found but has known interactions; shown in amber
 *  - [Suggestion] – exact name not found; fuzzy matches returned for user
 *  - [NotFound]   – no match at all; user prompted to re-scan or consult doctor
 */
sealed class DrugVerificationResult {

    data class Verified(
        // Arabic-facing
        val drugNameArabic: String,
        val category: String,
        val standardDosage: String,
        val usageArabic: String,
        // MOPH registry fields
        val drugNameEnglish: String,
        val registrationNumber: String,
        val strength: String,
        val presentation: String,
        val form: String,
        val agent: String,
        val manufacturer: String,
        val country: String,
        val responsiblePartyName: String,
        val responsiblePartyCountry: String
    ) : DrugVerificationResult()

    data class Warning(
        // Arabic-facing
        val drugNameArabic: String,
        val warningArabic: String,
        val interactingWith: List<String>,
        // MOPH registry fields
        val drugNameEnglish: String,
        val registrationNumber: String,
        val strength: String,
        val presentation: String,
        val form: String,
        val agent: String,
        val manufacturer: String,
        val country: String,
        val responsiblePartyName: String,
        val responsiblePartyCountry: String
    ) : DrugVerificationResult()

    data class Suggestion(
        val original: String,
        val candidates: List<String>,
        /** True when candidates came from token-level fuzzy matching (not a full-string hit). User must verify manually. */
        val fuzzy: Boolean = false
    ) : DrugVerificationResult()

    data class NotFound(val queriedName: String) : DrugVerificationResult()
}
