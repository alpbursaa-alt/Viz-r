package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.ExpertCritiqueReport
import com.example.domain.FixPriority
import com.example.domain.OverlayKind
import com.example.ui.theme.HorizonEmerald
import com.example.ui.theme.TiltCoral
import com.example.ui.theme.WarningGold

/**
 * Draws ML Kit bounding boxes, eye landmarks, pose skeleton, detected horizon,
 * and subtle 3×3 Rule of Thirds lines aligned over the fitted image rectangle.
 */
@Composable
fun AiOverlayCanvas(
    report: ExpertCritiqueReport,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Subtle Rule of Thirds grid
        val gridDash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
        val gridColor = Color.White.copy(alpha = 0.28f)
        for (i in 1..2) {
            val gx = w * (i / 3f)
            val gy = h * (i / 3f)
            drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1.2f, pathEffect = gridDash)
            drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1.2f, pathEffect = gridDash)
        }
        // Power points
        val thirds = listOf(1f / 3f, 2f / 3f)
        for (px in thirds) {
            for (py in thirds) {
                drawCircle(
                    color = primaryColor.copy(alpha = 0.65f),
                    radius = 4.5f,
                    center = Offset(w * px, h * py)
                )
            }
        }

        // Detected horizon line
        report.detectedHorizonNormY?.let { hy ->
            drawLine(
                color = WarningGold.copy(alpha = 0.78f),
                start = Offset(0f, hy * h),
                end = Offset(w, hy * h),
                strokeWidth = 2.4f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            )
        }

        // Pose skeleton lines
        report.poseLines.forEach { seg ->
            drawLine(
                color = HorizonEmerald.copy(alpha = 0.88f),
                start = Offset(seg.x1 * w, seg.y1 * h),
                end = Offset(seg.x2 * w, seg.y2 * h),
                strokeWidth = 4f,
                cap = StrokeCap.Round
            )
            drawCircle(Color.White, radius = 4f, center = Offset(seg.x1 * w, seg.y1 * h))
            drawCircle(Color.White, radius = 4f, center = Offset(seg.x2 * w, seg.y2 * h))
        }

        // Detected object / face boxes
        report.detectedBoxes.forEach { box ->
            val color = when (box.kind) {
                OverlayKind.FACE -> HorizonEmerald
                OverlayKind.PRIMARY_SUBJECT -> primaryColor
                OverlayKind.EDGE_WARNING -> TiltCoral
                OverlayKind.SECONDARY_OBJECT -> Color.White.copy(alpha = 0.75f)
            }
            val left = box.left * w
            val top = box.top * h
            val boxW = (box.right - box.left) * w
            val boxH = (box.bottom - box.top) * h
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(boxW.coerceAtLeast(4f), boxH.coerceAtLeast(4f)),
                cornerRadius = CornerRadius(10f, 10f),
                style = Stroke(width = if (box.kind == OverlayKind.SECONDARY_OBJECT) 2f else 3.2f)
            )
        }

        // Eye landmark dots
        report.eyePoints.forEach { eye ->
            val pt = Offset(eye.x * w, eye.y * h)
            drawCircle(color = HorizonEmerald.copy(alpha = 0.45f), radius = 10f, center = pt)
            drawCircle(color = Color.White, radius = 3.5f, center = pt)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpertAnalysisSection(
    report: ExpertCritiqueReport,
    modifier: Modifier = Modifier
) {
    val gradeColor = when {
        report.overallScore >= 85 -> HorizonEmerald
        report.overallScore >= 70 -> WarningGold
        else -> TiltCoral
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Expert Grade Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = gradeColor.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, gradeColor.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = gradeColor, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Uzman Değerlendirme · ${report.gradeTitle}",
                            style = MaterialTheme.typography.titleSmall,
                            color = gradeColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "Sahne: ${report.sceneCategory} (%${report.sceneConfidencePct} güven)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${report.modelsExecutedCount} yerel ML modeli · ${report.analysisDurationMs} ms · %100 çevrimdışı",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(gradeColor.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${report.overallScore}",
                        style = MaterialTheme.typography.titleLarge,
                        color = gradeColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Optical Telemetry Grid (Light, Color Harmony, Depth/Bokeh, Noise)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SignalTile(
                    icon = Icons.Rounded.WbSunny,
                    label = "Işık",
                    value = report.lightAnalysis,
                    accent = WarningGold,
                    modifier = Modifier.weight(1f)
                )
                SignalTile(
                    icon = Icons.Rounded.ColorLens,
                    label = "Renk Uyumu",
                    value = report.colorHarmony,
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SignalTile(
                    icon = Icons.Rounded.MyLocation,
                    label = "Odak & Derinlik",
                    value = report.depthSeparationSummary,
                    accent = HorizonEmerald,
                    modifier = Modifier.weight(1f)
                )
                SignalTile(
                    icon = Icons.Rounded.Grain,
                    label = "Gürültü / ISO",
                    value = report.noiseSummary,
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Detected Labels Chips
        if (report.topLabels.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                report.topLabels.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = "${item.nameTr} · %${item.confidencePct}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // Camera Settings Recommendation
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Önerilen Kamera Ayarları",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = report.cameraSettingsAdvice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Strengths
        if (report.strengths.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = HorizonEmerald.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, HorizonEmerald.copy(alpha = 0.28f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = HorizonEmerald, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Güçlü Yönler",
                            style = MaterialTheme.typography.titleSmall,
                            color = HorizonEmerald,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    report.strengths.forEach { s ->
                        Text(
                            text = "• $s",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Prioritized Expert Fixes
        if (report.prioritizedFixes.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = WarningGold, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Uzman İyileştirme Tavsiyeleri",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                report.prioritizedFixes.forEach { fix ->
                    val badgeColor = when (fix.priority) {
                        FixPriority.HIGH -> TiltCoral
                        FixPriority.MEDIUM -> WarningGold
                        FixPriority.POLISH -> MaterialTheme.colorScheme.primary
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = badgeColor.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = fix.priority.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeColor,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = fix.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = fix.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Çözüm: ${fix.actionTip}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // 8-Criterion Expert Breakdown
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Detaylı Uzman Kriter Puanları",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                report.subScores.forEach { criterion ->
                    val barColor = when {
                        criterion.score >= 82 -> HorizonEmerald
                        criterion.score >= 62 -> WarningGold
                        else -> TiltCoral
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = criterion.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${criterion.score}/100",
                                style = MaterialTheme.typography.labelSmall,
                                color = barColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { criterion.score / 100f },
                            color = barColor,
                            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                        Text(
                            text = criterion.diagnosis,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SignalTile(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3
            )
        }
    }
}
