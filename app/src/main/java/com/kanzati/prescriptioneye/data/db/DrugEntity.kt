package com.kanzati.prescriptioneye.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Represents a single drug record in the offline local database.
 *
 * All columns from the MOPH Lebanon registered drug list are stored verbatim,
 * plus Arabic-facing fields (warningArabic, usageArabic) for patient display.
 */
@Entity(
    tableName = "drugs",
    indices = [Index(value = ["nameArabic"]), Index(value = ["nameEnglish"])]
)
data class DrugEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    // ── MOPH registry fields ────────────────────────────────────────────

    /** MOPH internal code */
    val code: String = "",

    /** Official MOPH registration number (e.g. "31316/1") */
    val registrationNumber: String = "",

    /** Brand name as registered (English) */
    val nameEnglish: String,

    /** Strength (e.g. "500mg", "10%") */
    val strength: String = "",

    /** Presentation / pack size (e.g. "20 Tablets", "100ml") */
    val presentation: String = "",

    /** Dosage form (e.g. "Tablet", "Syrup", "Injection") */
    val form: String = "",

    /** Local agent / distributor name */
    val agent: String = "",

    /** Manufacturer name */
    val manufacturer: String = "",

    /** Manufacturer country */
    val country: String = "",

    /** Responsible party name */
    val responsiblePartyName: String = "",

    /** Responsible party country */
    val responsiblePartyCountry: String = "",

    // ── Arabic-facing fields ────────────────────────────────────────────

    /** Drug name as printed on Arabic packaging — used for fuzzy lookup */
    val nameArabic: String,

    /** Drug category in Arabic (e.g. "مسكن ألم", "مضاد حيوي") */
    val category: String = "",

    /** Standard adult dosage description */
    val standardDosage: String = "",

    /** Known interactions as comma-separated English drug names */
    val interactions: String = "",

    /** Maximum daily doses allowed */
    val maxDailyDoses: Int = 0,

    /** Whether the drug requires a prescription */
    val requiresPrescription: Boolean = true,

    /** Plain Arabic dialect warning for the patient */
    val warningArabic: String = "",

    /** Short Arabic description of what the drug is used for */
    val usageArabic: String = ""
)
