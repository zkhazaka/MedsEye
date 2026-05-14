package com.kanzati.prescriptioneye.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/**
 * Data Access Object for the offline drug registry.
 *
 * All queries are suspend functions so they execute on the Room-managed
 * IO dispatcher without blocking the main thread.
 */
@Dao
interface DrugDao {

    // ── Seeding ──────────────────────────────────────────────────────────

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(drugs: List<DrugEntity>)

    // ── Lookup ───────────────────────────────────────────────────────────

    /**
     * Exact match on Arabic name (case-insensitive via COLLATE NOCASE).
     * Primary lookup path after LLM extraction.
     */
    @Query("SELECT * FROM drugs WHERE nameArabic = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByArabicName(name: String): DrugEntity?

    /**
     * Partial match for when the LLM slightly mis-spells the Arabic name.
     * Returns up to 5 candidates so the UI can show alternatives.
     */
    @Query("SELECT * FROM drugs WHERE nameArabic LIKE '%' || :partial || '%' COLLATE NOCASE LIMIT 5")
    suspend fun searchByArabicName(partial: String): List<DrugEntity>

    /**
     * Exact match on English name – used when the LLM outputs an English
     * transliteration of the drug instead of the Arabic brand name.
     */
    @Query("SELECT * FROM drugs WHERE nameEnglish = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByEnglishName(name: String): DrugEntity?

    /**
     * Partial match on English name — catches "panadol" → "PANADOL",
     * "proxen" → "PROXEN", etc.
     */
    @Query("SELECT * FROM drugs WHERE nameEnglish LIKE '%' || :partial || '%' COLLATE NOCASE LIMIT 5")
    suspend fun searchByEnglishName(partial: String): List<DrugEntity>

    /**
     * Prefix match on English name — "TAVR" matches "TAVRICIN", "TAVRIX", etc.
     * Used as a deeper fallback when substring search returns nothing.
     */
    @Query("SELECT * FROM drugs WHERE nameEnglish LIKE :prefix || '%' COLLATE NOCASE LIMIT 8")
    suspend fun searchByEnglishPrefix(prefix: String): List<DrugEntity>

    /**
     * Returns every English drug name in the registry.
     * Used for offline similarity ranking (Dice coefficient) when all other
     * lookups fail.  Only names are fetched to keep the payload small.
     */
    @Query("SELECT nameEnglish FROM drugs")
    suspend fun getAllEnglishNames(): List<String>

    /**
     * Returns all drugs that interact with [drugEnglishName].
     * [interactions] column stores comma-separated English drug names.
     */
    @Query("""
        SELECT * FROM drugs
        WHERE ',' || interactions || ','
              LIKE '%,' || :drugEnglishName || ',%' COLLATE NOCASE
    """)
    suspend fun findInteractingDrugs(drugEnglishName: String): List<DrugEntity>

    /** Full table count – used only for seeding guard. */
    @Query("SELECT COUNT(*) FROM drugs")
    suspend fun count(): Int
}
