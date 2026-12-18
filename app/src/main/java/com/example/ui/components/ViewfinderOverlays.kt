package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.sensors.LevelZone
import com.example.sensors.classifyLevel
import com.example.ui.theme.HorizonEmerald
import com.example.ui.theme.TiltCoral
import com.example.ui.theme.WarningGold
import kotlin.math.abs

enum class GridOverlayType(val key: String) {
    OFF("off"),
    THIRDS("thirds"),
    GOLDEN("golden"),
    DIAGONAL("diagonal");

    companion object {
        fun fromKey(key: String): GridOverlayType =
            entries.firstOrNull { it.key == key } ?: THIRDS
    }
}

@Composable
fun CompositionGridOverlay(
    gridType: GridOverlayType,
    modifier: Modifier = Modifier,
    lineColor: Color = Color.White.copy(alpha = 0.42f)
) {
    if (gridType == GridOverlayType.OFF) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val stroke = 1.2.dp.toPx()

        when (gridType) {
            GridOverlayType.THIRDS -> {
                for (i in 1..2) {
                    val x = w * i / 3f
                    val y = h * i / 3f
                    drawLine(lineColor, Offset(x, 0f), Offset(x, h), strokeWidth = stroke)
                    drawLine(lineColor, Offset(0f, y), Offset(w, y), strokeWidth = stroke)
                }
                // Subtle power-point rings
                val dotR = 4.dp.toPx()
                for (ix in 1..2) {
                    for (iy in 1..2) {
                        drawCircle(
                            color = lineColor.copy(alpha = 0.7f),
                            radius = dotR,
                            center = Offset(w * ix / 3f, h * iy / 3f),
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                }
            }
            GridOverlayType.GOLDEN -> {
                val phi = 0.381966f
                val invPhi = 1f - phi
                drawLine(lineColor, Offset(w * phi, 0f), Offset(w * phi, h), strokeWidth = stroke)
                drawLine(lineColor, Offset(w * invPhi, 0f), Offset(w * invPhi, h), strokeWidth = stroke)
                drawLine(lineColor, Offset(0f, h * phi), Offset(w, h * phi), strokeWidth = stroke)
                drawLine(lineColor, Offset(0f, h * invPhi), Offset(w, h * invPhi), strokeWidth = stroke)

                // Golden spiral visual approximation guide
                val spiral = Path().apply {
                    moveTo(w * 0.05f, h * 0.95f)
                    cubicTo(w * 0.05f, h * 0.1f, w * 0.95f, h * 0.05f, w * 0.95f, h * 0.62f)
                    cubicTo(w * 0.95f, h * 0.92f, w * 0.50f, h * 0.92f, w * 0.45f, h * 0.62f)
                    cubicTo(w * 0.42f, h * 0.42f, w * 0.65f, h * 0.35f, w * 0.68f, h * 0.50f)
                }
                drawPath(
                    path = spiral,
                    color = Color(0xFFF5A623).copy(alpha = 0.6f),
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            GridOverlayType.DIAGONAL -> {
                drawLine(lineColor, Offset(0f, 0f), Offset(w, h), strokeWidth = stroke)
                drawLine(lineColor, Offset(w, 0f), Offset(0f, h), strokeWidth = stroke)
                // Baroque harmonic triangle accents
                drawLine(
                    lineColor.copy(alpha = 0.25f),
                    Offset(w * 0.25f, 0f),
                    Offset(w, h * 0.75f),
                    strokeWidth = stroke * 0.8f
                )
                drawLine(
                    lineColor.copy(alpha = 0.25f),
                    Offset(0f, h * 0.25f),
                    Offset(w * 0.75f, h),
                    strokeWidth = stroke * 0.8f
                )
            }
            GridOverlayType.OFF -> Unit
        }
    }
}

@Composable
fun SpiritLevelOverlay(
    rollDegrees: Float,
    modifier: Modifier = Modifier,
    showReadoutChip: Boolean = true
) {
    val absDeg = abs(rollDegrees)
    val zone = classifyLevel(absDeg)
    val targetColor = when (zone) {
        LevelZone.PERFECT -> HorizonEmerald
        LevelZone.ALMOST -> WarningGold
        LevelZone.TILTED -> TiltCoral
    }
    val indicatorColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 120),
        label = "levelColor"
    )

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val halfSpan = (size.width * 0.34f).coerceAtMost(150.dp.toPx())
            val gap = 22.dp.toPx()

            // Fixed outer reference horizon ticks
            drawLine(
                color = Color.White.copy(alpha = 0.45f),
                start = Offset(cx - halfSpan - 20.dp.toPx(), cy),
                end = Offset(cx - halfSpan - 4.dp.toPx(), cy),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = 0.45f),
                start = Offset(cx + halfSpan + 4.dp.toPx(), cy),
                end = Offset(cx + halfSpan + 20.dp.toPx(), cy),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Center precision reticle circle
            drawCircle(
                color = indicatorColor.copy(alpha = if (zone == LevelZone.PERFECT) 0.9f else 0.45f),
                radius = 12.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 1.6.dp.toPx())
            )

            // Rotating artificial horizon bar
            rotate(degrees = -rollDegrees, pivot = Offset(cx, cy)) {
                val barStroke = if (zone == LevelZone.PERFECT) 3.4.dp.toPx() else 2.6.dp.toPx()
                drawLine(
                    color = indicatorColor,
                    start = Offset(cx - halfSpan, cy),
                    end = Offset(cx - gap, cy),
                    strokeWidth = barStroke,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = indicatorColor,
                    start = Offset(cx + gap, cy),
                    end = Offset(cx + halfSpan, cy),
                    strokeWidth = barStroke,
                    cap = StrokeCap.Round
                )
                // Inner spirit bubble dot
                drawCircle(
                    color = indicatorColor,
                    radius = if (zone == LevelZone.PERFECT) 5.dp.toPx() else 3.5.dp.toPx(),
                    center = Offset(cx, cy)
                )
            }

            // Corner subtle optical framing ticks
            val pad = 18.dp.toPx()
            val len = 16.dp.toPx()
            val frameColor = Color.White.copy(alpha = 0.25f)
            val fw = 1.5.dp.toPx()
            drawArc(
                color = indicatorColor.copy(alpha = 0.16f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(cx - halfSpan * 0.6f, cy - halfSpan * 0.6f),
                size = Size(halfSpan * 1.2f, halfSpan * 1.2f),
                style = Stroke(width = 1.dp.toPx())
            )
            // Top-left
            drawLine(frameColor, Offset(pad, pad), Offset(pad + len, pad), fw)
            drawLine(frameColor, Offset(pad, pad), Offset(pad, pad + len), fw)
            // Top-right
            drawLine(frameColor, Offset(size.width - pad, pad), Offset(size.width - pad - len, pad), fw)
            drawLine(frameColor, Offset(size.width - pad, pad), Offset(size.width - pad, pad + len), fw)
        }

        if (showReadoutChip) {
            val sign = if (rollDegrees > 0.05f) "+" else if (rollDegrees < -0.05f) "-" else ""
            val formatted = "$sign${"%.1f".format(absDeg)}°"
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 68.dp)
                    .background(
                        color = Color.Black.copy(alpha = 0.58f),
                        shape = RoundedCornerShape(999.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = formatted,
                    style = MaterialTheme.typography.labelMedium,
                    color = indicatorColor
                )
            }
        }
    }
}
