package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.ui.theme.HorizonEmerald
import com.example.ui.theme.TiltCoral

@Composable
fun LiveHistogramHud(
    bins: FloatArray,
    overexposedRatio: Float,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = 0.62f))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.End
    ) {
        Canvas(
            modifier = Modifier
                .width(104.dp)
                .height(38.dp)
        ) {
            if (bins.isEmpty()) return@Canvas
            val barW = size.width / bins.size.toFloat()
            bins.forEachIndexed { idx, v ->
                val h = v.coerceIn(0f, 1f) * size.height
                val col = if (idx >= bins.size - 2 && overexposedRatio > 0.14f) TiltCoral
                else Color.White.copy(alpha = 0.82f)
                drawRect(
                    color = col,
                    topLeft = Offset(idx * barW, size.height - h),
                    size = Size((barW - 1f).coerceAtLeast(1f), h)
                )
            }
        }
        Text(
            text = if (overexposedRatio > 0.14f) "ZEBRA ${"%.0f".format(overexposedRatio * 100)}%" else "HIST",
            style = MaterialTheme.typography.labelSmall,
            color = if (overexposedRatio > 0.14f) TiltCoral else Color.White.copy(alpha = 0.72f)
        )
    }
}

@Composable
fun ZebraOverexposureOverlay(
    overexposedRatio: Float,
    modifier: Modifier = Modifier
) {
    if (overexposedRatio <= 0.12f) return
    val intensity = ((overexposedRatio - 0.12f) * 3f).coerceIn(0.18f, 0.55f)
    Canvas(modifier = modifier.fillMaxSize()) {
        val spacing = 18.dp.toPx()
        var x = -size.height
        while (x < size.width + size.height) {
            drawLine(
                color = TiltCoral.copy(alpha = intensity),
                start = Offset(x, 0f),
                end = Offset(x + size.height * 0.25f, size.height * 0.25f),
                strokeWidth = 3.dp.toPx()
            )
            x += spacing
        }
    }
}

@Composable
fun FocusPeakingOverlay(
    peakingScore: Float,
    modifier: Modifier = Modifier
) {
    val peakColor = if (peakingScore >= 0.45f) HorizonEmerald else Color(0xFFFFD166)
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val inset = 22.dp.toPx()
            val bracket = 26.dp.toPx()
            val w = size.width
            val h = size.height
            val stroke = (1.5f + peakingScore * 2f).dp.toPx()
            // Top-left & bottom-right crisp peaking corners
            drawLine(peakColor, Offset(inset, inset), Offset(inset + bracket, inset), stroke)
            drawLine(peakColor, Offset(inset, inset), Offset(inset, inset + bracket), stroke)
            drawLine(peakColor, Offset(w - inset, inset), Offset(w - inset - bracket, inset), stroke)
            drawLine(peakColor, Offset(w - inset, inset), Offset(w - inset, inset + bracket), stroke)
            drawLine(peakColor, Offset(inset, h - inset), Offset(inset + bracket, h - inset), stroke)
            drawLine(peakColor, Offset(inset, h - inset), Offset(inset, h - inset - bracket), stroke)
            drawLine(peakColor, Offset(w - inset, h - inset), Offset(w - inset - bracket, h - inset), stroke)
            drawLine(peakColor, Offset(w - inset, h - inset), Offset(w - inset, h - inset - bracket), stroke)
        }
        Text(
            text = "PEAK ${"%.0f".format(peakingScore * 100)}%",
            style = MaterialTheme.typography.labelSmall,
            color = peakColor,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp, top = 74.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.Black.copy(alpha = 0.6f))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
