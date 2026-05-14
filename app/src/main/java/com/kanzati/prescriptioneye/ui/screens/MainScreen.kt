package com.kanzati.prescriptioneye.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.ui.text.input.KeyboardType
import com.kanzati.prescriptioneye.camera.CameraManager
import com.kanzati.prescriptioneye.domain.model.PrescriptionUiState
import com.kanzati.prescriptioneye.tts.ArabicTtsManager
import com.kanzati.prescriptioneye.ui.components.CapturedPhotoCard
import com.kanzati.prescriptioneye.ui.viewmodel.PrescriptionViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Root screen composable for MedsEye.
 *
 * Manages the full user journey:
 *  Idle → camera preview + drug scan button + gallery picker
 *  Analyzing → full-screen loading with status message
 *  Verifying → full-screen loading with status message
 *  DrugInfo → scrollable drug detail card (name, explanation, registry info)
 *  Error → error card with retry button
 *
 * All Arabic strings are RTL-aware and sized for elderly users (≥18sp body).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: PrescriptionViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsState()
    val history by viewModel.historyFlow.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedHistoryRecord by remember { mutableStateOf<com.kanzati.prescriptioneye.data.db.ScanHistoryEntity?>(null) }

    // ── Camera & TTS Setup ────────────────────────────────────────────────
    val cameraManager = remember { CameraManager(context) }
    val ttsManager = remember { ArabicTtsManager(context) }
    var ttsReady by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        ttsManager.initialize(
            onReady = { ttsReady = true },
            onError = { /* TTS unavailable – button will be disabled */ }
        )
    }

    DisposableEffect(lifecycleOwner) {
        onDispose {
            cameraManager.release()
            ttsManager.shutdown()
        }
    }

    // ── Camera Permission ─────────────────────────────────────────────────
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // ── Scaffold ──────────────────────────────────────────────────────────
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "MedsEye 👁",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(onClick = { selectedTab = 2 }) {
                        Icon(
                            imageVector        = Icons.Default.Info,
                            contentDescription = "About",
                            tint               = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        bottomBar = {}
    ) { innerPadding ->

        when (selectedTab) {
            2 -> AboutScreen(onBack = { selectedTab = 0 })
            1 -> if (selectedHistoryRecord != null) {
                HistoryDetailScreen(
                    record     = selectedHistoryRecord!!,
                    viewModel  = viewModel,
                    ttsManager = ttsManager,
                    ttsReady   = ttsReady,
                    onBack     = {
                        viewModel.clearHistoryDetail()
                        selectedHistoryRecord = null
                    }
                )
            } else {
                HistoryScreen(
                    history       = history,
                    onBack        = { selectedTab = 0 },
                    onItemClick   = { record -> selectedHistoryRecord = record },
                    onDeleteEntry = { id -> viewModel.deleteHistoryEntry(id) },
                    onClearAll    = { viewModel.clearHistory() },
                    modifier      = Modifier.padding(innerPadding)
                )
            }
            else -> AnimatedContent(
                targetState = uiState,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "main_content",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) { state ->
                BackHandler(enabled = state !is PrescriptionUiState.Idle) {
                    ttsManager.stop()
                    viewModel.resetToIdle()
                }

                when (state) {
                    is PrescriptionUiState.Idle -> {
                        IdleContent(
                            hasCameraPermission = hasCameraPermission,
                            cameraManager = cameraManager,
                            lifecycleOwner = lifecycleOwner,
                            onScanDrug = { bitmap -> viewModel.identifyDrug(bitmap) },
                            onShowHistory = { selectedTab = 1 },
                            coroutineScope = coroutineScope
                        )
                    }

                    is PrescriptionUiState.Analyzing -> {
                        LoadingContent(message = "جاري التعرف على الدواء…\nانتظر لحظة")
                    }

                    is PrescriptionUiState.Verifying -> {
                        LoadingContent(message = "جاري التحقق من قاعدة بيانات الأدوية…")
                    }

                    is PrescriptionUiState.DrugInfo -> {
                        DrugInfoContent(
                            state = state,
                            ttsManager = ttsManager,
                            ttsReady = ttsReady,
                            viewModel = viewModel,
                            onSelectCandidate = { name -> viewModel.selectDrugInfoCandidate(name) },
                            onScanAgain = { ttsManager.stop(); viewModel.resetToIdle() }
                        )
                    }

                    is PrescriptionUiState.Error -> {
                        ErrorContent(
                            messageArabic = state.messageArabic,
                            onRetry = { viewModel.resetToIdle() }
                        )
                    }
                }
            }
        }
    }
}

// ── Screen sections ───────────────────────────────────────────────────────────

@Composable
private fun IdleContent(
    hasCameraPermission: Boolean,
    cameraManager: CameraManager,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    onScanDrug: (Bitmap) -> Unit,
    onShowHistory: () -> Unit,
    coroutineScope: kotlinx.coroutines.CoroutineScope
) {
    val context = LocalContext.current
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            coroutineScope.launch(Dispatchers.IO) {
                var bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(context.contentResolver, it)
                    ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        decoder.isMutableRequired = true
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, it)
                }
                if (bitmap.config != Bitmap.Config.ARGB_8888) {
                    bitmap = bitmap.copy(Bitmap.Config.ARGB_8888, true)
                }
                withContext(Dispatchers.Main) {
                    onScanDrug(bitmap)
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (hasCameraPermission) {
            // ── Full-screen CameraX Preview ───────────────────────────────
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).also { previewView ->
                        cameraManager.startCamera(lifecycleOwner, previewView)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // ── Scanner frame overlay ─────────────────────────────────────
            ScannerOverlay(modifier = Modifier.fillMaxSize())

            // ── Action Buttons ───────────────────────────────────────────
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Hint label
                Text(
                    text = "وجّه الكاميرا نحو علبة الدواء أو اختر من المعرض",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(
                            color = Color.Black.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Gallery — directly scan drug from gallery
                    FloatingActionButton(
                        onClick = { galleryLauncher.launch("image/*") },
                        modifier = Modifier.size(56.dp),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = "اختر من المعرض",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    // Scan Drug box (primary, larger)
                    FloatingActionButton(
                        onClick = {
                            coroutineScope.launch {
                                onScanDrug(cameraManager.capturePhoto())
                            }
                        },
                        modifier = Modifier.size(72.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = "صوّر علبة الدواء",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    // History
                    FloatingActionButton(
                        onClick = onShowHistory,
                        modifier = Modifier.size(56.dp),
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "السجل",
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                // Button labels
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "معرض",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.width(56.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Text(
                        text = "تعرف على الدواء",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.width(72.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Text(
                        text = "السجل",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.width(56.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        } else {
            // ── Permission Denied UI ──────────────────────────────────────
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "MedsEye يحتاج إذن الكاميرا لتصوير علب الأدوية",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(32.dp)
                )
            }
        }
    }
}

@Composable
private fun ScannerOverlay(modifier: Modifier = Modifier) {
    // Pulsing corner brackets to guide the user's framing
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.85f)
                .height(220.dp)
                .border(
                    width = 3.dp,
                    color = Color.White.copy(alpha = alpha),
                    shape = RoundedCornerShape(12.dp)
                )
        )
    }
}

@Composable
private fun LoadingContent(message: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(64.dp),
            strokeWidth = 5.dp,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 20.sp),
            textAlign = TextAlign.Center,
            lineHeight = 30.sp
        )
    }
}

@Composable
private fun DrugInfoContent(
    state: PrescriptionUiState.DrugInfo,
    ttsManager: ArabicTtsManager,
    ttsReady: Boolean,
    viewModel: PrescriptionViewModel,
    onSelectCandidate: (name: String) -> Unit,
    onScanAgain: () -> Unit
) {
    var isPlaying by remember { mutableStateOf(false) }
    val chatMessages by viewModel.chatMessages.collectAsState()
    val isChatLoading by viewModel.isChatLoading.collectAsState()
    var chatInput by rememberSaveable { mutableStateOf("") }

    val drugContext = remember(state) { buildDrugContext(state) }

    var autoPlayed by remember { mutableStateOf(false) }
    LaunchedEffect(ttsReady) {
        if (ttsReady && !autoPlayed && state.explanationArabic.isNotBlank()) {
            autoPlayed = true
            isPlaying = true
            val textToSpeak = buildString {
                append(state.scannedName)
                append(".\n")
                append(state.explanationArabic)
            }
            ttsManager.speak(textToSpeak, onDone = { isPlaying = false })
        }
    }

    // Build English info lines from verification registry data
    val englishInfoLines = buildList<Pair<String, String>> {
        when (val v = state.verification) {
            is com.kanzati.prescriptioneye.domain.model.DrugVerificationResult.Verified -> {
                if (v.category.isNotBlank())      add("Category" to v.category)
                if (v.form.isNotBlank() || v.strength.isNotBlank()) {
                    val fs = listOf(v.form, v.strength).filter { it.isNotBlank() }.joinToString(" · ")
                    add("Form" to fs)
                }
                if (v.standardDosage.isNotBlank()) add("Std. Dosage" to v.standardDosage)
                if (v.manufacturer.isNotBlank())   add("Manufacturer" to v.manufacturer)
            }
            is com.kanzati.prescriptioneye.domain.model.DrugVerificationResult.Warning -> {
                if (v.form.isNotBlank() || v.strength.isNotBlank()) {
                    val fs = listOf(v.form, v.strength).filter { it.isNotBlank() }.joinToString(" · ")
                    add("Form" to fs)
                }
                if (v.manufacturer.isNotBlank()) add("Manufacturer" to v.manufacturer)
            }
            else -> {}
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ── 1. Photo at top ───────────────────────────────────────────
            state.capturedBitmap?.let {
                CapturedPhotoCard(bitmap = it, label = "Drug Photo")
            }

            // ── 2. Drug identity header ───────────────────────────────────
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
                        // Verification badge
                        val badgeColor = when (state.verification) {
                            is com.kanzati.prescriptioneye.domain.model.DrugVerificationResult.Verified   -> Color(0xFF2E7D32)
                            is com.kanzati.prescriptioneye.domain.model.DrugVerificationResult.Warning    -> Color(0xFFE65100)
                            is com.kanzati.prescriptioneye.domain.model.DrugVerificationResult.Suggestion -> Color(0xFFF57F17)
                            is com.kanzati.prescriptioneye.domain.model.DrugVerificationResult.NotFound   -> Color(0xFFC62828)
                        }
                        val badgeLabel = when (state.verification) {
                            is com.kanzati.prescriptioneye.domain.model.DrugVerificationResult.Verified   -> "Verified"
                            is com.kanzati.prescriptioneye.domain.model.DrugVerificationResult.Warning    -> "Warning"
                            is com.kanzati.prescriptioneye.domain.model.DrugVerificationResult.Suggestion -> "Review"
                            is com.kanzati.prescriptioneye.domain.model.DrugVerificationResult.NotFound   -> "Not Found"
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(badgeColor.copy(alpha = 0.14f))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (state.verification is com.kanzati.prescriptioneye.domain.model.DrugVerificationResult.Verified)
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

            // ── 3. English description (registry data) ────────────────────
            if (englishInfoLines.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape    = RoundedCornerShape(20.dp),
                    colors   = CardDefaults.cardColors(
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

            // ── 4. Arabic explanation (Gemma-generated) ───────────────────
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
                                    text  = "شرح الدواء",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                                    fontWeight = FontWeight.Bold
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
                                    textDirection = androidx.compose.ui.text.style.TextDirection.Rtl
                                ),
                                color    = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // ── Audio button ──────────────────────────────────────────
                Button(
                    onClick = {
                        if (isPlaying) {
                            ttsManager.stop()
                            isPlaying = false
                        } else {
                            isPlaying = true
                            val textToSpeak = buildString {
                                append(state.scannedName)
                                append(".\n")
                                append(state.explanationArabic)
                            }
                            ttsManager.speak(textToSpeak, onDone = { isPlaying = false })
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
                        text     = if (isPlaying) "Stop Audio · إيقاف" else "Listen · اسمع الشرح",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // ── 5. Verification / registry card ───────────────────────────
            com.kanzati.prescriptioneye.ui.components.DrugInfoVerificationCard(
                verification      = state.verification,
                onSelectCandidate = onSelectCandidate
            )

            // ── Chat section ──────────────────────────────────────────────
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text(
                text       = "Ask About This Drug",
                style      = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color      = MaterialTheme.colorScheme.primary
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Text(
                text  = "اسأل عن الدواء",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
            }

            // Predefined quick questions
            val quickQuestions = listOf(
                "شو هي الأعراض الجانبية؟",
                "هل آخذه قبل أو بعد الأكل؟",
                "هل هو آمن للحامل أو المرضع؟",
                "شو إذا نسيت جرعة؟"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickQuestions.forEach { question ->
                    SuggestionChip(
                        onClick = {
                            if (!isChatLoading) {
                                viewModel.askDrugQuestion(question, drugContext)
                            }
                        },
                        label = {
                            Text(
                                text = question,
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        enabled = !isChatLoading,
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            labelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                }
            }

            // Chat message bubbles
            chatMessages.forEach { msg ->
                ChatBubble(msg)
            }

            // Loading indicator while model is thinking
            if (isChatLoading) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start
                ) {
                    Card(
                        shape = RoundedCornerShape(12.dp, 12.dp, 12.dp, 2.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "جاري التفكير…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Chat input field + send button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = chatInput,
                    onValueChange = { chatInput = it },
                    placeholder = {
                        Text(
                            "اكتب سؤالك هنا…",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Send
                    ),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            val q = chatInput.trim()
                            if (q.isNotEmpty() && !isChatLoading) {
                                viewModel.askDrugQuestion(q, drugContext)
                                chatInput = ""
                            }
                        }
                    ),
                    enabled = !isChatLoading
                )
                Button(
                    onClick = {
                        val q = chatInput.trim()
                        if (q.isNotEmpty()) {
                            viewModel.askDrugQuestion(q, drugContext)
                            chatInput = ""
                        }
                    },
                    enabled = chatInput.isNotBlank() && !isChatLoading,
                    shape = CircleShape,
                    modifier = Modifier.size(52.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Send,
                        contentDescription = "إرسال",
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Scan again button
            OutlinedButton(
                onClick = onScanAgain,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("مسح دواء آخر", fontSize = 16.sp)
            }
        }
    }
}

@Composable
private fun ChatBubble(msg: com.kanzati.prescriptioneye.ui.viewmodel.ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
    ) {
        Card(
            shape = if (msg.isUser)
                RoundedCornerShape(12.dp, 2.dp, 12.dp, 12.dp)
            else
                RoundedCornerShape(2.dp, 12.dp, 12.dp, 12.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (msg.isUser)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.surfaceVariant
            ),
            modifier = Modifier.fillMaxWidth(0.85f)
        ) {
            Text(
                text = msg.text,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    textDirection = androidx.compose.ui.text.style.TextDirection.Rtl
                ),
                color = if (msg.isUser)
                    MaterialTheme.colorScheme.onPrimary
                else
                    MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }
}

private fun buildDrugContext(state: PrescriptionUiState.DrugInfo): String = buildString {
    appendLine("اسم الدواء: ${state.scannedName}")
    if (state.explanationArabic.isNotBlank()) {
        appendLine("الشرح: ${state.explanationArabic}")
    }
    when (val v = state.verification) {
        is com.kanzati.prescriptioneye.domain.model.DrugVerificationResult.Verified -> {
            if (v.category.isNotBlank()) appendLine("التصنيف: ${v.category}")
            if (v.standardDosage.isNotBlank()) appendLine("الجرعة المعيارية: ${v.standardDosage}")
            if (v.form.isNotBlank()) appendLine("الشكل الصيدلاني: ${v.form}")
            if (v.strength.isNotBlank()) appendLine("التركيز: ${v.strength}")
            if (v.manufacturer.isNotBlank()) appendLine("الشركة المصنعة: ${v.manufacturer}")
        }
        is com.kanzati.prescriptioneye.domain.model.DrugVerificationResult.Warning -> {
            if (v.warningArabic.isNotBlank()) appendLine("تحذير: ${v.warningArabic}")
            if (v.interactingWith.isNotEmpty()) appendLine("تفاعلات مع: ${v.interactingWith.joinToString(", ")}")
            if (v.form.isNotBlank()) appendLine("الشكل الصيدلاني: ${v.form}")
            if (v.strength.isNotBlank()) appendLine("التركيز: ${v.strength}")
        }
        else -> {}
    }
}

@Composable
private fun ErrorContent(
    messageArabic: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.ErrorOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(72.dp)
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = messageArabic,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 20.sp),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface,
            lineHeight = 30.sp
        )
        Spacer(Modifier.height(32.dp))
        Button(
            onClick = onRetry,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            )
        ) {
            Text("حاول مرة ثانية", fontSize = 18.sp)
        }
    }
}
