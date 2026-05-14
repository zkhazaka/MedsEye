package com.kanzati.prescriptioneye.domain.repository

import com.kanzati.prescriptioneye.domain.model.DrugVerificationResult

/**
 * Abstract contract for the offline drug registry.
 *
 * Backed by [com.kanzati.prescriptioneye.data.repository.DrugRepositoryImpl]
 * which delegates to Room. Tests can substitute a fake implementation.
 */
interface DrugRepository {

    /**
     * Looks up [drugName] (Arabic or English) in the local database.
     *
     * Resolution order:
     *  1. Exact Arabic match
     *  2. Exact English match
     *  3. Partial Arabic fuzzy match (returns [DrugVerificationResult.Suggestion])
     *  4. Not found
     *
     * If found, also checks for any known interactions stored in the DB.
     */
    suspend fun verifyDrug(drugName: String): DrugVerificationResult
}
