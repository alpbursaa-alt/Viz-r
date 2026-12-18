package com.example.ui.components

import android.graphics.BitmapFactory
import android.media.ExifInterface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.ExpertCritiqueReport
import com.example.sensors.ExifExplanation
import com.example.sensors.PhotoQualityReport
import com.example.ui.theme.HorizonEmerald
import com.example.ui.theme.TiltCoral
import com.example.ui.theme.WarningGold
import java.io.File
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoAnalysisSheet(
    filePath: String,
    correctedFilePath: String?,
    report: PhotoQualityReport,
    exif: ExifExplanation,
    selectedTag: String,
    cloudAiNotice: String?,
    expertReport: ExpertCritiqueReport? = null,
    isRunningMl: Boolean = false,
    onSelectTag: (String) -> Unit,
    onAutoStraighten: () -> Unit,
    onRequestCloudAi: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    showSaveActions: Boolean = true
) {
    var showCorrected by remember(correctedFilePath) { mutableStateOf(!correctedFilePath.isNullOrBlank()) }
    var showAiOverlay by remember(expertReport) { mutableStateOf(expertReport != null) }
    val displayPath = if (showCorrected && !correctedFilePath.isNullOrBlank()) correctedFilePath else filePath
    val imageAspectRatio = remember(displayPath) { computeOrientedAspectRatio(displayPath) }

    val effectiveScore = expertReport?.overallScore ?: report.overallScore
    val scoreColor = when {
        effectiveScore >= 80 -> HorizonEmerald
        effectiveScore >= 60 -> WarningGold
        else -> TiltCoral
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.analysis_result_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (abs(report.horizonTiltDeg) <= 1.0f) {
                            stringResource(R.string.level_perfect, "%.1f".format(abs(report.horizonTiltDeg)))
                        } else if (report.horizonTiltDeg > 0f) {
                            stringResource(R.string.level_tilt_right, "%.1f".format(abs(report.horizonTiltDeg)))
                        } else {
                            stringResource(R.string.level_tilt_left, "%.1f".format(abs(report.horizonTiltDeg)))
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (abs(report.horizonTiltDeg) <= 1.5f) HorizonEmerald else WarningGold
                    )
                }
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(scoreColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$effectiveScore",
                        style = MaterialTheme.typography.titleLarge,
                        color = scoreColor
                    )
                }
            }

            // Image Preview with pixel-aligned AI Overlay toggle
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = if (expertReport != null) {
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(imageAspectRatio.coerceIn(0.62f, 2.0f))
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                    }
                ) {
                    AsyncImage(
                        model = File(displayPath),
                        contentDescription = report.summaryFeedback,
                        contentScale = if (expertReport != null) ContentScale.FillBounds else ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    if (expertReport != null && showAiOverlay) {
                        AiOverlayCanvas(
                            report = expertReport,
                            modifier = Modifier.matchParentSize()
                        )
                    }
                }

                // Overlay controls
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (expertReport != null) {
                        FilterChip(
                            selected = showAiOverlay,
                            onClick = { showAiOverlay = !showAiOverlay },
                            leadingIcon = { Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            label = { Text("AI Katman", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    if (!correctedFilePath.isNullOrBlank()) {
                        FilterChip(
                            selected = !showCorrected,
                            onClick = { showCorrected = false },
                            label = { Text(stringResource(R.string.analysis_mark_before), style = MaterialTheme.typography.labelSmall) }
                        )
                        FilterChip(
                            selected = showCorrected,
                            onClick = { showCorrected = true },
                            label = { Text(stringResource(R.string.analysis_mark_after), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            // One-tap Horizon Auto-Straighten
            if (abs(report.horizonTiltDeg) >= 1.2f && correctedFilePath.isNullOrBlank()) {
                Button(
                    onClick = onAutoStraighten,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("analysis_auto_fix_button")
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.analysis_auto_fix))
                }
            } else if (!correctedFilePath.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = HorizonEmerald.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = stringResource(R.string.analysis_auto_fixed, "%.1f".format(abs(report.horizonTiltDeg))),
                        style = MaterialTheme.typography.labelMedium,
                        color = HorizonEmerald,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // On-device 4-model ML Expert Analysis CTA
            Button(
                onClick = onRequestCloudAi,
                enabled = !isRunningMl,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("analysis_cloud_ai_button")
            ) {
                if (isRunningMl) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "4 ML modeli analiz ediyor...")
                } else {
                    Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (expertReport != null) "Uzman ML Analizini Yenile" else stringResource(R.string.analysis_cloud_ai_btn)
                    )
                }
            }

            // Rich Expert ML Report (when executed)
            if (expertReport != null) {
                ExpertAnalysisSection(report = expertReport)
            } else if (!cloudAiNotice.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = HorizonEmerald.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, HorizonEmerald.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = cloudAiNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Fast Baseline Summary & 5-Criteria Bars (shown when expert report isn't open yet)
            if (expertReport == null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                ) {
                    Text(
                        text = report.summaryFeedback,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(14.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ScoreBar(stringResource(R.string.analysis_score_sharpness), report.sharpnessScore)
                        ScoreBar(stringResource(R.string.analysis_score_exposure), report.exposureScore)
                        ScoreBar(stringResource(R.string.analysis_score_composition), report.compositionScore)
                        ScoreBar(stringResource(R.string.analysis_score_light), report.lightScore)
                        ScoreBar(stringResource(R.string.analysis_score_color), report.colorScore)
                    }
                }
            }

            // Mini Luminance Histogram
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0D1014))
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                val bins = report.histogramBins
                if (bins.isNotEmpty()) {
                    val barW = size.width / bins.size.toFloat()
                    bins.forEachIndexed { idx, v ->
                        val h = (v.coerceIn(0f, 1f) * size.height)
                        val barColor = if (idx >= bins.size - 2 && report.overexposedFraction > 0.1f) {
                            TiltCoral
                        } else {
                            Color.White.copy(alpha = 0.78f)
                        }
                        drawRect(
                            color = barColor,
                            topLeft = Offset(idx * barW, size.height - h),
                            size = Size((barW - 1.5f).coerceAtLeast(1f), h)
                        )
                    }
                }
            }

            // Crop Suggestion
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Crop, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${stringResource(R.string.analysis_crop_tip)}: ${report.cropSuggestion}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // EXIF Explainer
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = HorizonEmerald, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.analysis_exif_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = HorizonEmerald
                        )
                    }
                    Text(
                        text = exif.technicalLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    exif.plainTurkishNotes.forEach { note ->
                        Text(
                            text = "• $note",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (showSaveActions) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedTag == "before",
                        onClick = { onSelectTag("before") },
                        label = { Text(stringResource(R.string.analysis_mark_before)) }
                    )
                    FilterChip(
                        selected = selectedTag == "after",
                        onClick = { onSelectTag("after") },
                        label = { Text(stringResource(R.string.analysis_mark_after)) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Text(text = stringResource(R.string.analysis_retake))
                    }
                    Button(
                        onClick = onSave,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HorizonEmerald,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier.weight(1.4f).height(50.dp).testTag("analysis_save_button")
                    ) {
                        Text(text = stringResource(R.string.analysis_save_gallery))
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

private fun computeOrientedAspectRatio(path: String): Float {
    val file = File(path)
    if (!file.exists()) return 4f / 3f
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, opts)
    var w = opts.outWidth.toFloat()
    var h = opts.outHeight.toFloat()
    if (w <= 0f || h <= 0f) return 4f / 3f
    val orientation = runCatching {
        ExifInterface(file.absolutePath).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    if (orientation == ExifInterface.ORIENTATION_ROTATE_90 || orientation == ExifInterface.ORIENTATION_ROTATE_270) {
        val tmp = w
        w = h
        h = tmp
    }
    return (w / h).coerceIn(0.55f, 2.2f)
}

@Composable
private fun ScoreBar(label: String, score: Int) {
    val barColor = when {
        score >= 80 -> HorizonEmerald
        score >= 60 -> WarningGold
        else -> TiltCoral
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(88.dp)
        )
        LinearProgressIndicator(
            progress = { score / 100f },
            color = barColor,
            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
            modifier = Modifier
                .weight(1f)
                .height(7.dp)
                .clip(RoundedCornerShape(999.dp))
        )
        Text(
            text = "$score",
            style = MaterialTheme.typography.labelSmall,
            color = barColor,
            modifier = Modifier.width(26.dp)
        )
    }
}
