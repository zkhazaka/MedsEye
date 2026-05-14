package com.kanzati.prescriptioneye.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kanzati.prescriptioneye.data.db.ScanHistoryEntity
import com.kanzati.prescriptioneye.domain.model.DrugVerificationResult
import com.kanzati.prescriptioneye.domain.model.PrescriptionUiState
import com.kanzati.prescriptioneye.tts.ArabicTtsManager
import com.kanzati.prescriptioneye.ui.components.CapturedPhotoCard
import com.kanzati.prescriptioneye.ui.components.DrugInfoVerificationCard
import com.kanzati.prescriptioneye.ui.viewmodel.PrescriptionViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryDetailScreen(
    record: ScanHistoryEntity,
    viewModel: PrescriptionViewModel,
    ttsManager: ArabicTtsManager,
    ttsReady: Boolean,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val detailState by viewModel.historyDetailState.collectAsState()

    LaunchedEffect(record.id) {
        viewModel.loadHistoryRecord(record)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (record.type == "PRESCRIPTION")
                            "Prescription Details · تفاصيل الوصفة"
                        else
                            "Drug Details · تفاصيل الدواء",
                        style      = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor         = MaterialTheme.colorScheme.primary,
                    titleContentColor      = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { innerPadding ->

        when (val state = detailState) {

            // ── Still loading ──────────────────────────────────────────────
            null -> Box(
                modifier         = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(56.dp), strokeWidth = 4.dp)
                    Text(
                        text      = "Loading…",
                        style     = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp),
                        textAlign = TextAlign.Center
                    )
                }
            }

            // ── Drug scan result ───────────────────────────────────────────
            is PrescriptionUiState.DrugInfo -> {
                DrugHistoryDetail(
                    state      = state,
                    ttsManager = ttsManager,
                    ttsReady   = ttsReady,
                    onBack     = onBack,
                    modifier   = Modifier.padding(innerPadding)
                )
            }

            // ── Error ──────────────────────────────────────────────────────
            is PrescriptionUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text      = state.messageArabic,
                            style     = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp),
                            textAlign = TextAlign.Center
                        )
                        OutlinedButton(onClick = onBack) {
                            Text("Back · رجوع", fontSize = 16.sp)
                        }
                    }
                }
            }

            else -> Box(
                modifier         = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }
        }
    }
}

// ── Drug scan history detail ──────────────────────────────────────────────────

@Composable
private fun DrugHistoryDetail(
    state: PrescriptionUiState.DrugInfo,
    ttsManager: ArabicTtsManager,
    ttsReady: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isPlaying by remember { mutableStateOf(false) }

    // Build English info lines from verification registry data
    val englishInfoLines = buildList<Pair<String, String>> {
        when (val v = state.verification) {
            is DrugVerificationResult.Verified -> {
                if (v.category.isNotBlank())      add("Category" to v.category)
                if (v.form.isNotBlank() || v.strength.isNotBlank()) {
                    val fs = listOf(v.form, v.strength).filter { it.isNotBlank() }.joinToString(" · ")
                    add("Form" to fs)
                }
                if (v.standardDosage.isNotBlank()) add("Std. Dosage" to v.standardDosage)
                if (v.manufacturer.isNotBlank())   add("Manufacturer" to v.manufacturer)
            }
            is DrugVerificationResult.Warning -> {
                if (v.form.isNotBlank() || v.strength.isNotBlank()) {
                    val fs = listOf(v.form, v.strength).filter { it.isNotBlank() }.joinToString(" · ")
                    add("Form" to fs)
                }
                if (v.manufacturer.isNotBlank()) add("Manufacturer" to v.manufacturer)
            }
            else -> {}
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {

        // ── 1. Photo at top ───────────────────────────────────────────────
        state.capturedBitmap?.let {
            CapturedPhotoCard(bitmap = it, label = "Drug Photo")
        }

        // ── 2. Drug identity header ───────────────────────────────────────
        val badgeColor = when (state.verification) {
            is DrugVerificationResult.Verified   -> Color(0xFF2E7D32)
            is DrugVerificationResult.Warning    -> Color(0xFFE65100)
            is DrugVerificationResult.Suggestion -> Color(0xFFF57F17)
            is DrugVerificationResult.NotFound   -> Color(0xFFC62828)
        }
        val badgeLabel = when (state.verification) {
            is DrugVerificationResult.Verified   -> "Verified"
            is DrugVerificationResult.Warning    -> "Warning"
            is DrugVerificationResult.Suggestion -> "Review"
            is DrugVerificationResult.NotFound   -> "Not Found"
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape    = RoundedCornerShape(20.dp),
            colors   = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer
            )
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier              = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment     = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text  = "Identified Drug",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.65f)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text       = state.scannedName,
                            style      = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color      = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(badgeColor.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (state.verification is DrugVerificationResult.Verified)
                                Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint     = badgeColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text       = badgeLabel,
                            style      = MaterialTheme.typography.labelSmall,
                            color      = badgeColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // ── 3. English description ────────────────────────────────────────
        if (englishInfoLines.isNotEmpty()) {
            Card(
                modifier  = Modifier.fillMaxWidth(),
                shape     = RoundedCornerShape(20.dp),
                colors    = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector        = Icons.Outlined.Translate,
                            contentDescription = null,
                            tint               = MaterialTheme.colorScheme.primary,
                            modifier           = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text       = "Drug Information (English)",
                            style      = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color      = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(
                        color     = MaterialTheme.colorScheme.outlineVariant,
                        thickness = 0.8.dp
                    )
                    Spacer(Modifier.height(10.dp))
                    englishInfoLines.forEach { (label, value) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text     = label,
                                style    = MaterialTheme.typography.bodySmall,
                                color    = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                modifier = Modifier.width(100.dp)
                            )
                            Text(
                                text       = value,
                                style      = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color      = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                modifier   = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // ── 4. Arabic explanation ─────────────────────────────────────────
        if (state.explanationArabic.isNotBlank()) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape    = RoundedCornerShape(20.dp),
                    colors   = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector        = Icons.Outlined.MedicalServices,
                                contentDescription = null,
                                tint               = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                                modifier           = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text       = "شرح الدواء",
                                style      = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color      = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(
                            color     = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f),
                            thickness = 0.8.dp
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text  = state.explanationArabic,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize      = 18.sp,
                                lineHeight    = 30.sp,
                                textDirection = TextDirection.Rtl
                            ),
                            color    = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // ── Audio button ──────────────────────────────────────────────
            Button(
                onClick = {
                    if (isPlaying) {
                        ttsManager.stop()
                        isPlaying = false
                    } else {
                        isPlaying = true
                        ttsManager.speak(
                            text   = "${state.scannedName}.\n${state.explanationArabic}",
                            onDone = { isPlaying = false }
                        )
                    }
                },
                enabled  = ttsReady,
                modifier = Modifier.fillMaxWidth(),
                shape    = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector        = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = null
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text       = if (isPlaying) "Stop Audio · إيقاف" else "Listen · اسمع الشرح",
                    fontSize   = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // ── 5. Verification / registry card ──────────────────────────────
        DrugInfoVerificationCard(
            verification      = state.verification,
            onSelectCandidate = { /* no re-verification from history */ }
        )

        // ── 6. Back button ────────────────────────────────────────────────
        OutlinedButton(
            onClick  = onBack,
            modifier = Modifier.fillMaxWidth(),
            shape    = RoundedCornerShape(14.dp)
        ) {
            Text("Back to History · رجوع إلى السجل", fontSize = 15.sp)
        }
    }
}
