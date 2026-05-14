package com.kanzati.prescriptioneye.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ElevatedFilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kanzati.prescriptioneye.domain.model.DrugVerificationResult

// ── Verification state colors ─────────────────────────────────────────────────

private val ColorVerified   = Color(0xFF2E7D32)
private val ColorWarning    = Color(0xFFE65100)
private val ColorSuggestion = Color(0xFFF57F17)
private val ColorNotFound   = Color(0xFFC62828)

private fun verificationColor(v: DrugVerificationResult): Color = when (v) {
    is DrugVerificationResult.Verified   -> ColorVerified
    is DrugVerificationResult.Warning    -> ColorWarning
    is DrugVerificationResult.Suggestion -> ColorSuggestion
    is DrugVerificationResult.NotFound   -> ColorNotFound
}

// ── Captured photo hero card ──────────────────────────────────────────────────

@Composable
fun CapturedPhotoCard(bitmap: Bitmap, label: String) {
    ElevatedCard(
        modifier  = Modifier.fillMaxWidth(),
        shape     = RoundedCornerShape(24.dp),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 4.dp)
    ) {
        Box {
            Image(
                bitmap             = bitmap.asImageBitmap(),
                contentDescription = label,
                modifier           = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 320.dp),
                contentScale       = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomStart)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector        = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint               = Color.White.copy(alpha = 0.85f),
                        modifier           = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text       = label,
                        style      = MaterialTheme.typography.labelLarge,
                        color      = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

// ── Drug info verification card (used in DrugInfo screen & history) ───────────

@Composable
fun DrugInfoVerificationCard(
    verification: DrugVerificationResult,
    onSelectCandidate: (name: String) -> Unit
) {
    ElevatedCard(
        modifier  = Modifier.fillMaxWidth(),
        shape     = RoundedCornerShape(20.dp),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .background(verificationColor(verification))
            )
            Column(modifier = Modifier.padding(18.dp)) {
                VerificationSection(
                    verification      = verification,
                    onSelectCandidate = onSelectCandidate
                )
            }
        }
    }
}

// ── Verification section ──────────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VerificationSection(
    verification: DrugVerificationResult,
    onSelectCandidate: (String) -> Unit
) {
    var registryExpanded by remember { mutableStateOf(false) }
    val statusColor = verificationColor(verification)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {

        // ── Status headline ───────────────────────────────────────────────
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = when (verification) {
                    is DrugVerificationResult.Verified -> Icons.Default.CheckCircle
                    else                               -> Icons.Default.Warning
                },
                contentDescription = null,
                tint     = statusColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = when (verification) {
                        is DrugVerificationResult.Verified   -> "Officially registered · الدواء موثوق ومسجّل"
                        is DrugVerificationResult.Warning    -> "Interaction warning · تنبيه: تفاعل دوائي"
                        is DrugVerificationResult.Suggestion ->
                            if (verification.fuzzy) "Approximate results — verify carefully"
                            else "Did you mean one of these?"
                        is DrugVerificationResult.NotFound   -> "Not found in database · غير موجود"
                    },
                    style      = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color      = statusColor
                )

                Spacer(Modifier.height(6.dp))

                when (verification) {
                    is DrugVerificationResult.Verified -> {
                        val hasEnglishInfo = listOf(
                            verification.category,
                            verification.form,
                            verification.strength,
                            verification.standardDosage
                        ).any { it.isNotBlank() }

                        if (hasEnglishInfo) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector        = Icons.Outlined.Translate,
                                        contentDescription = null,
                                        tint               = MaterialTheme.colorScheme.primary,
                                        modifier           = Modifier.size(12.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text       = "English",
                                        style      = MaterialTheme.typography.labelSmall,
                                        color      = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (verification.category.isNotBlank())
                                    EnglishInfoRow("Category", verification.category)
                                if (verification.form.isNotBlank() || verification.strength.isNotBlank()) {
                                    val formStr = listOf(verification.form, verification.strength)
                                        .filter { it.isNotBlank() }.joinToString(" · ")
                                    EnglishInfoRow("Form", formStr)
                                }
                                if (verification.standardDosage.isNotBlank())
                                    EnglishInfoRow("Std. Dosage", verification.standardDosage)
                            }
                            Spacer(Modifier.height(6.dp))
                        }

                        if (verification.usageArabic.isNotBlank()) {
                            Text(
                                text  = verification.usageArabic,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    textDirection = TextDirection.Rtl
                                ),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                            )
                        }
                    }

                    is DrugVerificationResult.Warning -> {
                        if (verification.form.isNotBlank() || verification.strength.isNotBlank()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector        = Icons.Outlined.Translate,
                                        contentDescription = null,
                                        tint               = MaterialTheme.colorScheme.primary,
                                        modifier           = Modifier.size(12.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text       = "English",
                                        style      = MaterialTheme.typography.labelSmall,
                                        color      = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                val formStr = listOf(verification.form, verification.strength)
                                    .filter { it.isNotBlank() }.joinToString(" · ")
                                EnglishInfoRow("Form", formStr)
                            }
                            Spacer(Modifier.height(6.dp))
                        }

                        Text(
                            text  = verification.warningArabic,
                            style = MaterialTheme.typography.bodySmall.copy(
                                textDirection = TextDirection.Rtl
                            ),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }

                    is DrugVerificationResult.NotFound -> {
                        Text(
                            text  = "Queried name: \"${verification.queriedName}\"\nConsult your doctor or pharmacist.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text  = "الاسم المُقروء: \"${verification.queriedName}\"\nاستشر طبيبك أو الصيدلاني.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                textDirection = TextDirection.Rtl
                            ),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                        )
                    }

                    else -> {}
                }
            }
        }

        // ── Suggestion candidates ─────────────────────────────────────────
        if (verification is DrugVerificationResult.Suggestion) {
            if (verification.fuzzy) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ColorWarning.copy(alpha = 0.08f))
                        .padding(10.dp)
                ) {
                    Text(
                        text  = "Drug not found by exact name. The options below are the closest matches — select the correct one or check with your doctor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFBF360C)
                    )
                }
            }
            Text(
                text  = "Tap the correct drug name to confirm:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement   = Arrangement.spacedBy(6.dp),
                modifier              = Modifier.fillMaxWidth()
            ) {
                verification.candidates.forEach { candidate ->
                    ElevatedFilterChip(
                        selected = false,
                        onClick  = { onSelectCandidate(candidate) },
                        label    = {
                            Text(
                                text       = candidate,
                                style      = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.elevatedFilterChipColors(
                            containerColor = statusColor.copy(alpha = 0.09f),
                            labelColor     = statusColor
                        )
                    )
                }
            }
        }

        // ── Expandable registry (Verified / Warning only) ─────────────────
        if (verification is DrugVerificationResult.Verified ||
            verification is DrugVerificationResult.Warning
        ) {
            val fields    = registryFields(verification)
            val hasFields = fields.any { it.second.isNotBlank() }

            if (hasFields) {
                TextButton(
                    onClick  = { registryExpanded = !registryExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text  = if (registryExpanded) "Hide Registry Details" else "View Official Registry Details",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.weight(1f))
                    Icon(
                        imageVector = if (registryExpanded) Icons.Default.ExpandLess
                                      else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint     = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                AnimatedVisibility(
                    visible = registryExpanded,
                    enter   = expandVertically() + fadeIn(),
                    exit    = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text(
                            text       = "Ministry of Health Registry Data",
                            style      = MaterialTheme.typography.labelSmall,
                            color      = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(2.dp))
                        fields.forEach { (label, value) ->
                            if (value.isNotBlank()) RegistryDetailRow(label = label, value = value)
                        }
                        if (verification is DrugVerificationResult.Warning &&
                            verification.interactingWith.isNotEmpty()
                        ) {
                            RegistryDetailRow(
                                label = "Interacts with",
                                value = verification.interactingWith.joinToString(", ")
                            )
                        }
                    }
                }
            }
        }
    }
}

// ── Shared helpers ────────────────────────────────────────────────────────────

@Composable
internal fun EnglishInfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text       = "$label:",
            style      = MaterialTheme.typography.labelSmall,
            color      = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            fontWeight = FontWeight.Medium,
            modifier   = Modifier.width(80.dp)
        )
        Text(
            text       = value,
            style      = MaterialTheme.typography.labelSmall,
            color      = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
            fontWeight = FontWeight.SemiBold,
            modifier   = Modifier.weight(1f)
        )
    }
}

@Composable
private fun RegistryDetailRow(label: String, value: String) {
    Row(
        modifier              = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text     = label,
            style    = MaterialTheme.typography.bodySmall,
            color    = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f),
            modifier = Modifier.weight(0.42f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text       = value,
            style      = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color      = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier   = Modifier.weight(0.58f)
        )
    }
}

private fun registryFields(v: DrugVerificationResult): List<Pair<String, String>> = when (v) {
    is DrugVerificationResult.Verified -> listOf(
        "English Name"  to v.drugNameEnglish,
        "Reg. Number"   to v.registrationNumber,
        "Category"      to v.category,
        "Strength"      to v.strength,
        "Form"          to v.form,
        "Presentation"  to v.presentation,
        "Std. Dosage"   to v.standardDosage,
        "Agent"         to v.agent,
        "Manufacturer"  to v.manufacturer,
        "Country"       to v.country,
        "Responsible"   to v.responsiblePartyName,
        "Resp. Country" to v.responsiblePartyCountry
    )
    is DrugVerificationResult.Warning -> listOf(
        "English Name"  to v.drugNameEnglish,
        "Reg. Number"   to v.registrationNumber,
        "Strength"      to v.strength,
        "Form"          to v.form,
        "Presentation"  to v.presentation,
        "Agent"         to v.agent,
        "Manufacturer"  to v.manufacturer,
        "Country"       to v.country,
        "Responsible"   to v.responsiblePartyName,
        "Resp. Country" to v.responsiblePartyCountry
    )
    else -> emptyList()
}
