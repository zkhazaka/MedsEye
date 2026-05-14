package com.kanzati.prescriptioneye.domain.model

import android.graphics.Bitmap

sealed class PrescriptionUiState {

    object Idle      : PrescriptionUiState()
    object Analyzing : PrescriptionUiState()
    object Verifying : PrescriptionUiState()

    data class DrugInfo(
        val scannedName: String,
        val verification: DrugVerificationResult,
        val explanationArabic: String = "",
        val capturedBitmap: Bitmap? = null
    ) : PrescriptionUiState()

    data class Error(
        val messageArabic: String,
        val technicalReason: String = ""
    ) : PrescriptionUiState()
}
