package com.kanzati.prescriptioneye.ui.viewmodel

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kanzati.prescriptioneye.ai.GemmaInferenceException
import com.kanzati.prescriptioneye.ai.GemmaInferenceManager
import com.kanzati.prescriptioneye.data.db.ScanHistoryDao
import com.kanzati.prescriptioneye.data.db.ScanHistoryEntity
import com.kanzati.prescriptioneye.domain.model.DrugVerificationResult
import com.kanzati.prescriptioneye.domain.model.PrescriptionUiState
import com.kanzati.prescriptioneye.domain.repository.DrugRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

private const val TAG = "MedsEyeViewModel"

@HiltViewModel
class PrescriptionViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val gemmaManager: GemmaInferenceManager,
    private val drugRepository: DrugRepository,
    private val historyDao: ScanHistoryDao
) : ViewModel() {

    private val _uiState = MutableStateFlow<PrescriptionUiState>(PrescriptionUiState.Idle)
    val uiState: StateFlow<PrescriptionUiState> = _uiState.asStateFlow()

    val historyFlow: StateFlow<List<ScanHistoryEntity>> = historyDao
        .observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _historyDetailState = MutableStateFlow<PrescriptionUiState?>(null)
    val historyDetailState: StateFlow<PrescriptionUiState?> = _historyDetailState.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    // ── Public API ────────────────────────────────────────────────────────

    fun identifyDrug(bitmap: Bitmap) {
        viewModelScope.launch {
            try {
                _uiState.value = PrescriptionUiState.Analyzing
                val drugName = gemmaManager.identifyDrugFromImage(bitmap)

                if (drugName.isBlank()) {
                    _uiState.value = PrescriptionUiState.Error(
                        "ما قدرت أقرأ اسم الدواء. صوّر الواجهة الأمامية للعلبة.",
                        "identifyDrugFromImage returned blank"
                    )
                    return@launch
                }

                _uiState.value = PrescriptionUiState.Verifying
                val verification = verifyDrugSafety(drugName)
                val explanation  = gemmaManager.explainDrug(drugName)

                _uiState.value = PrescriptionUiState.DrugInfo(
                    scannedName       = drugName,
                    verification      = verification,
                    explanationArabic = explanation,
                    capturedBitmap    = bitmap
                )

                saveDrugScanToHistory(bitmap, drugName, explanation)

            } catch (e: GemmaInferenceException) {
                _uiState.value = PrescriptionUiState.Error(e.userMessageArabic, e.technicalReason)
            } catch (e: Exception) {
                _uiState.value = PrescriptionUiState.Error(
                    "صار خطأ غير متوقع. حاول مرة ثانية.", e.message ?: "Unknown"
                )
            }
        }
    }

    fun selectDrugInfoCandidate(candidateName: String) {
        viewModelScope.launch {
            val current = _uiState.value as? PrescriptionUiState.DrugInfo ?: return@launch
            _uiState.value = current.copy(verification = verifyDrugSafety(candidateName))
        }
    }

    fun loadHistoryRecord(record: ScanHistoryEntity) {
        _historyDetailState.value = null
        viewModelScope.launch {
            try {
                val bitmap: Bitmap? = withContext(Dispatchers.IO) {
                    record.imagePath.takeIf { it.isNotBlank() }?.let { BitmapFactory.decodeFile(it) }
                }
                val verification = verifyDrugSafety(record.scannedDrugName)
                _historyDetailState.value = PrescriptionUiState.DrugInfo(
                    scannedName       = record.scannedDrugName,
                    verification      = verification,
                    explanationArabic = record.explanationArabic,
                    capturedBitmap    = bitmap
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load history record ${record.id}", e)
                _historyDetailState.value = PrescriptionUiState.Error(
                    "تعذّر تحميل النتيجة. حاول مرة ثانية.", e.message ?: ""
                )
            }
        }
    }

    fun clearHistoryDetail() {
        _historyDetailState.value = null
    }

    fun deleteHistoryEntry(id: Long) {
        viewModelScope.launch {
            historyFlow.value.find { it.id == id }?.imagePath
                ?.takeIf { it.isNotBlank() }
                ?.let { File(it).delete() }
            historyDao.deleteById(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            historyFlow.value.forEach { record ->
                if (record.imagePath.isNotBlank()) File(record.imagePath).delete()
            }
            historyDao.deleteAll()
        }
    }

    fun askDrugQuestion(question: String, drugContext: String) {
        _chatMessages.update { it + ChatMessage(question, isUser = true) }
        _isChatLoading.value = true
        viewModelScope.launch {
            try {
                val answer = gemmaManager.askAboutDrug(question, drugContext)
                _chatMessages.update { it + ChatMessage(answer, isUser = false) }
            } catch (e: Exception) {
                Log.e(TAG, "Chat inference error", e)
                _chatMessages.update { it + ChatMessage("صار خطأ. حاول مرة ثانية.", isUser = false) }
            } finally {
                _isChatLoading.value = false
            }
        }
    }

    fun clearChat() {
        _chatMessages.value = emptyList()
        _isChatLoading.value = false
    }

    fun resetToIdle() {
        clearChat()
        _uiState.value = PrescriptionUiState.Idle
    }

    override fun onCleared() {
        super.onCleared()
        gemmaManager.release()
    }

    // ── Private helpers ───────────────────────────────────────────────────

    private suspend fun verifyDrugSafety(drugName: String): DrugVerificationResult =
        drugRepository.verifyDrug(drugName)

    private suspend fun saveBitmapToFile(bitmap: Bitmap): String =
        withContext(Dispatchers.IO) {
            try {
                val file = File(context.filesDir, "scan_${System.currentTimeMillis()}.jpg")
                file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 80, it) }
                file.absolutePath
            } catch (e: Exception) {
                Log.w(TAG, "Could not save scan image", e)
                ""
            }
        }

    private fun saveDrugScanToHistory(bitmap: Bitmap, drugName: String, explanation: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val imagePath = saveBitmapToFile(bitmap)
                historyDao.insert(
                    ScanHistoryEntity(
                        type              = "DRUG",
                        imagePath         = imagePath,
                        scannedDrugName   = drugName,
                        explanationArabic = explanation
                    )
                )
            } catch (e: Exception) {
                Log.w(TAG, "Failed to save drug scan to history", e)
            }
        }
    }
}
