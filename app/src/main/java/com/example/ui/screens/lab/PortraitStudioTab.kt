package com.example.ui.screens.lab

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ApertureAmber
import com.example.ui.theme.HorizonEmerald
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private enum class PortraitLightPreset(
    val label: String,
    val angleDeg: Float,
    val elevationDeg: Float,
    val summary: String
) {
    REMBRANDT(
        "Rembrandt",
        45f,
        42f,
        "Gölge taraftaki yanakta karakteristik küçük ışık üçgeni oluşur; sinematik ve dramatik portreler için klasiktir."
    ),
    BUTTERFLY(
        "Kelebek",
        0f,
        55f,
        "Işık doğrudan üst-önden gelir; burun altında küçük bir kelebek gölgesi bırakır, moda ve güzellik çekimlerinin favorisidir."
    ),
    SPLIT(
        "Split",
        88f,
        15f,
        "Yüzün tam yarısı aydınlık, diğer yarısı derin gölgede kalır. Güçlü karakter ve gizemli anlatım sunar."
    ),
    LOOP(
        "Loop",
        30f,
        32f,
        "Burun gölgesi yanağa doğru hafif kıvrılır; yumuşak ve her yüz tipine yakışan doğal stüdyo ışığıdır."
    ),
    BROAD(
        "Geniş (Broad)",
        -42f,
        28f,
        "Kameraya dönük geniş yanak aydınlatılır; yüzü daha dolgun ve sıcak gösterir."
    ),
    SHORT(
        "Dar (Short)",
        56f,
        30f,
        "Kameradan uzak olan dar taraf aydınlatılır; yüzü daha ince ve heykelsi derinlikli gösterir."
    )
}

/**
 * Interactive 2D/3D portrait lighting studio simulator compatible with every Android device
 * and emulator without requiring physical ARCore/Vulkan hardware.
 */
@Composable
fun PortraitStudioTab(modifier: Modifier = Modifier) {
    var activePreset by remember { mutableStateOf(PortraitLightPreset.REMBRANDT) }
    var keyAngleDeg by remember { mutableFloatStateOf(45f) } // -90..90 horizontal angle
    var elevationDeg by remember { mutableFloatStateOf(42f) } // 0..75 vertical angle

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.studio_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = stringResource(R.string.studio_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(PortraitLightPreset.entries) { preset ->
                FilterChip(
                    selected = activePreset == preset,
                    onClick = {
                        activePreset = preset
                        keyAngleDeg = preset.angleDeg
                        elevationDeg = preset.elevationDeg
                    },
                    label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("studio_preset_${preset.name.lowercase()}")
                )
            }
        }

        // Interactive 3D-shaded Portrait Face Canvas + Top-down Key Light Diagram
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(270.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF0A0D12))
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dx = change.position.x - cx
                        val dy = change.position.y - cy
                        val deg = Math.toDegrees(atan2(dx.toDouble(), (-dy).toDouble())).toFloat()
                        keyAngleDeg = deg.coerceIn(-90f, 90f)
                        elevationDeg = ((1f - (change.position.y / size.height)) * 75f).coerceIn(5f, 75f)
                    }
                }
                .testTag("studio_light_canvas")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height * 0.52f
                val headR = size.minDimension * 0.28f

                // Compute specular light direction
                val rad = Math.toRadians(keyAngleDeg.toDouble())
                val lightX = cx + (sin(rad) * headR * 0.95f).toFloat()
                val lightY = cy - (cos(Math.toRadians(elevationDeg.toDouble())) * headR * 0.65f).toFloat()

                // Ambient halo on lit side
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ApertureAmber.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(
                            cx + (sin(rad) * headR * 1.4f).toFloat(),
                            cy - headR * 0.5f
                        ),
                        radius = headR * 2.2f
                    ),
                    radius = headR * 2.2f,
                    center = Offset(cx, cy)
                )

                // Shoulders silhouette
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF4F5560), Color(0xFF15181E)),
                        center = Offset(lightX, cy + headR * 0.7f),
                        radius = headR * 2.2f
                    ),
                    topLeft = Offset(cx - headR * 1.45f, cy + headR * 0.85f),
                    size = Size(headR * 2.9f, headR * 1.5f)
                )

                // 3D-shaded sculpted head oval
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFE0BE),
                            Color(0xFFD6A882),
                            Color(0xFF483A33),
                            Color(0xFF171315)
                        ),
                        center = Offset(lightX, lightY),
                        radius = headR * 2.05f
                    ),
                    topLeft = Offset(cx - headR * 0.82f, cy - headR),
                    size = Size(headR * 1.64f, headR * 2.0f)
                )

                // Subtle facial structure shadow markers (eyes/nose)
                val noseShift = (sin(rad) * -8f).toFloat()
                val shadowAlpha = 0.45f
                drawCircle(Color(0xFF1A1516).copy(alpha = shadowAlpha), 5.dp.toPx(), Offset(cx - headR * 0.30f, cy - headR * 0.14f))
                drawCircle(Color(0xFF1A1516).copy(alpha = shadowAlpha), 5.dp.toPx(), Offset(cx + headR * 0.30f, cy - headR * 0.14f))
                // Catchlight inside eyes
                drawCircle(Color.White.copy(alpha = 0.75f), 1.8.dp.toPx(), Offset(cx - headR * 0.30f + sin(rad).toFloat() * 2f, cy - headR * 0.16f))
                drawCircle(Color.White.copy(alpha = 0.75f), 1.8.dp.toPx(), Offset(cx + headR * 0.30f + sin(rad).toFloat() * 2f, cy - headR * 0.16f))
                // Nose bridge & cast shadow
                drawLine(
                    color = Color(0xFF2B201E).copy(alpha = 0.5f),
                    start = Offset(cx, cy - headR * 0.05f),
                    end = Offset(cx + noseShift, cy + headR * 0.28f),
                    strokeWidth = 4.dp.toPx()
                )

                // Top-right mini overhead studio diagram
                val dCx = size.width - 54.dp.toPx()
                val dCy = 52.dp.toPx()
                val dR = 32.dp.toPx()
                drawCircle(Color.White.copy(alpha = 0.2f), dR, Offset(dCx, dCy), style = Stroke(1.2.dp.toPx()))
                drawCircle(Color.White.copy(alpha = 0.8f), 6.dp.toPx(), Offset(dCx, dCy))
                val orbX = dCx + (sin(rad) * dR).toFloat()
                val orbY = dCy + (cos(rad) * dR * 0.85f).toFloat()
                drawLine(ApertureAmber.copy(alpha = 0.55f), Offset(orbX, orbY), Offset(dCx, dCy), 1.5.dp.toPx())
                drawCircle(ApertureAmber, 6.dp.toPx(), Offset(orbX, orbY))
                // Camera bottom dot
                drawCircle(HorizonEmerald, 4.dp.toPx(), Offset(dCx, dCy + dR))
            }

            Text(
                text = "Açı: ${"%.0f".format(keyAngleDeg)}° · Yükseklik: ${"%.0f".format(elevationDeg)}°",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
            )
        }

        // Sliders
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.studio_key_angle), style = MaterialTheme.typography.titleSmall)
                    Text("${"%.0f".format(keyAngleDeg)}°", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Slider(value = keyAngleDeg, onValueChange = { keyAngleDeg = it }, valueRange = -90f..90f)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.studio_key_height), style = MaterialTheme.typography.titleSmall)
                    Text("${"%.0f".format(elevationDeg)}°", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Slider(value = elevationDeg, onValueChange = { elevationDeg = it }, valueRange = 5f..75f)
            }
        }

        // Preset Explanation Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, HorizonEmerald.copy(alpha = 0.35f))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = activePreset.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = HorizonEmerald
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = activePreset.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}
