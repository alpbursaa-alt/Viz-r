package com.example.ui.screens.lab

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.HorizonEmerald
import com.example.ui.theme.TiltCoral
import com.example.ui.theme.WarningGold
import kotlin.math.abs
import kotlin.math.log2
import kotlin.random.Random

private val APERTURE_STOPS = listOf(1.4f, 2.0f, 2.8f, 4.0f, 5.6f, 8.0f, 11.0f, 16.0f)
private val SHUTTER_STOPS = listOf(2.0f, 1.0f, 0.5f, 0.25f, 1/8f, 1/30f, 1/60f, 1/250f, 1/500f, 1/1000f, 1/2000f, 1/4000f)
private val SHUTTER_LABELS = listOf("2s", "1s", "1/2s", "1/4s", "1/8s", "1/30s", "1/60s", "1/250s", "1/500s", "1/1000s", "1/2000s", "1/4000s")
private val ISO_STOPS = listOf(100, 200, 400, 800, 1600, 3200, 6400)

private enum class ExposureChallenge(val sceneDrawable: Int) {
    WATERFALL(R.drawable.img_scene_waterfall),
    RUNNER(R.drawable.img_scene_runner),
    PORTRAIT(R.drawable.img_scene_runner)
}

@Composable
fun ExposureSimulatorTab(
    onChallengeWon: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeChallenge by remember { mutableStateOf(ExposureChallenge.WATERFALL) }
    var apertureIdx by remember { mutableIntStateOf(4) } // f/5.6
    var shutterIdx by remember { mutableIntStateOf(6) }  // 1/60s
    var isoIdx by remember { mutableIntStateOf(1) }      // ISO 200
    var feedbackMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val fStop = APERTURE_STOPS[apertureIdx]
    val shutterSec = SHUTTER_STOPS[shutterIdx]
    val iso = ISO_STOPS[isoIdx]

    // Baseline scene brightness tuned so f/5.6, 1/60, ISO 200 ≈ 0 EV
    val baselineEv = log2((5.6f * 5.6f) / (1f / 60f)) - log2(200f / 100f)
    val currentEv = log2((fStop * fStop) / shutterSec) - log2(iso / 100f)
    // Lower EV number means MORE light enters sensor
    val evOffset = (baselineEv - currentEv).coerceIn(-3.5f, 3.5f)

    // Visual simulation factors
    val motionBlurDp = when {
        shutterSec >= 0.5f -> 7.dp
        shutterSec >= 0.1f -> 4.dp
        shutterSec >= 1f / 60f -> 1.5.dp
        else -> 0.dp
    }
    val noiseAlpha = ((isoIdx - 1).coerceAtLeast(0) / 5f) * 0.42f
    val bokehStrength = ((4 - apertureIdx).coerceAtLeast(0) / 4f) * 0.72f

    val meterColor = when {
        abs(evOffset) <= 0.7f -> HorizonEmerald
        abs(evOffset) <= 1.6f -> WarningGold
        else -> TiltCoral
    }

    val grainPoints = remember {
        val rng = Random(42)
        List(320) { Triple(rng.nextFloat(), rng.nextFloat(), rng.nextBoolean()) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.exposure_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )

        // Mini-game challenge selector
        Text(
            text = stringResource(R.string.exposure_challenge_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ChallengeChip(
                label = "İpek Şelale",
                selected = activeChallenge == ExposureChallenge.WATERFALL,
                onClick = {
                    activeChallenge = ExposureChallenge.WATERFALL
                    feedbackMessage = null
                },
                modifier = Modifier.weight(1f)
            )
            ChallengeChip(
                label = "Koşucu Dondur",
                selected = activeChallenge == ExposureChallenge.RUNNER,
                onClick = {
                    activeChallenge = ExposureChallenge.RUNNER
                    feedbackMessage = null
                },
                modifier = Modifier.weight(1f)
            )
            ChallengeChip(
                label = "Bokeh Portre",
                selected = activeChallenge == ExposureChallenge.PORTRAIT,
                onClick = {
                    activeChallenge = ExposureChallenge.PORTRAIT
                    feedbackMessage = null
                },
                modifier = Modifier.weight(1f)
            )
        }

        // Live Simulated Photo Preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color.Black)
        ) {
            Image(
                painter = painterResource(id = activeChallenge.sceneDrawable),
                contentDescription = stringResource(R.string.exposure_title),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(motionBlurDp)
            )

            // Simulated Depth-of-Field edge vignette when wide aperture (f/1.4 - f/2.8)
            if (bokehStrength > 0.05f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Transparent,
                                    Color(0xFF0D1014).copy(alpha = bokehStrength * 0.65f)
                                )
                            )
                        )
                )
            }

            // Brightness / EV exposure overlay
            if (evOffset < -0.1f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = ((-evOffset) / 3.8f).coerceIn(0f, 0.85f)))
                )
            } else if (evOffset > 0.1f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = (evOffset / 4.2f).coerceIn(0f, 0.78f)))
                )
            }

            // ISO Noise / Grain overlay
            if (noiseAlpha > 0.02f) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    grainPoints.forEach { (fx, fy, bright) ->
                        drawCircle(
                            color = if (bright) Color.White.copy(alpha = noiseAlpha)
                            else Color.Black.copy(alpha = noiseAlpha * 0.85f),
                            radius = 1.4.dp.toPx(),
                            center = Offset(fx * size.width, fy * size.height)
                        )
                    }
                }
            }

            // Viewfinder Telemetry Strip at Bottom
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "f/$fStop   ${SHUTTER_LABELS[shutterIdx]}   ISO $iso",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )
                Text(
                    text = "${if (evOffset >= 0) "+" else ""}${"%.1f".format(evOffset)} EV",
                    style = MaterialTheme.typography.labelMedium,
                    color = meterColor
                )
            }
        }

        // Effect Indicator Badges
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricPill(
                label = stringResource(R.string.exposure_dof_label),
                value = if (fStop <= 2.8f) "Sığ (Bokeh)" else if (fStop <= 8f) "Dengeli" else "Geniş (Net)",
                modifier = Modifier.weight(1f)
            )
            MetricPill(
                label = stringResource(R.string.exposure_motion_label),
                value = if (shutterSec >= 0.25f) "İpeksi Akış" else if (shutterSec <= 1f / 500f) "Donmuş" else "Hafif Akış",
                modifier = Modifier.weight(1f)
            )
            MetricPill(
                label = stringResource(R.string.exposure_noise_label),
                value = if (iso <= 400) "Temiz" else if (iso <= 1600) "Orta" else "Yüksek",
                modifier = Modifier.weight(1f)
            )
        }

        // Sliders Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SliderRow(
                    label = stringResource(R.string.exposure_aperture),
                    valueText = "f/$fStop",
                    value = apertureIdx.toFloat(),
                    max = (APERTURE_STOPS.size - 1).toFloat(),
                    onValueChange = { apertureIdx = it.toInt(); feedbackMessage = null },
                    testTag = "slider_aperture"
                )
                SliderRow(
                    label = stringResource(R.string.exposure_shutter),
                    valueText = SHUTTER_LABELS[shutterIdx],
                    value = shutterIdx.toFloat(),
                    max = (SHUTTER_STOPS.size - 1).toFloat(),
                    onValueChange = { shutterIdx = it.toInt(); feedbackMessage = null },
                    testTag = "slider_shutter"
                )
                SliderRow(
                    label = stringResource(R.string.exposure_iso),
                    valueText = "ISO $iso",
                    value = isoIdx.toFloat(),
                    max = (ISO_STOPS.size - 1).toFloat(),
                    onValueChange = { isoIdx = it.toInt(); feedbackMessage = null },
                    testTag = "slider_iso"
                )
            }
        }

        // Goal Validation Button & Feedback
        Button(
            onClick = {
                val (won, msg) = when (activeChallenge) {
                    ExposureChallenge.WATERFALL -> {
                        val slowEnough = shutterSec >= 0.25f
                        val balanced = abs(evOffset) <= 1.2f
                        if (slowEnough && balanced) {
                            onChallengeWon()
                            true to "Harika! Yavaş enstantane (${SHUTTER_LABELS[shutterIdx]}) suyu ipek gibi akıttı ve pozlama dengeli."
                        } else if (!slowEnough) {
                            false to "İpucu: Şelaleyi ipek gibi yumuşatmak için enstantaneyi 1/4s veya daha yavaş yap!"
                        } else {
                            false to "Hareket güzel ama kare ${if (evOffset > 0) "aşırı parlak" else "karanlık"}. Diyaframı f/11–f/16 ve ISO'yu 100 yapmayı dene."
                        }
                    }
                    ExposureChallenge.RUNNER -> {
                        val fastEnough = shutterSec <= 1f / 500f
                        val lowNoise = iso <= 1600
                        if (fastEnough && abs(evOffset) <= 1.4f && lowNoise) {
                            onChallengeWon()
                            true to "Mükemmel! ${SHUTTER_LABELS[shutterIdx]} ile koşucuyu bulanıklık olmadan havada dondurdun."
                        } else if (!fastEnough) {
                            false to "İpucu: Hızlı hareketi dondurmak için enstantaneyi 1/500s veya daha hızlı seç!"
                        } else {
                            false to "Pozlama veya kumlanmayı dengelemek için diyaframı aç (f/1.4–f/2.8) ve ISO'yu 400–1600 aralığında tut."
                        }
                    }
                    ExposureChallenge.PORTRAIT -> {
                        val wideOpen = fStop <= 2.8f
                        if (wideOpen && abs(evOffset) <= 1.3f) {
                            onChallengeWon()
                            true to "Şahane! f/$fStop geniş diyafram ile sığ alan derinliği (yumuşak arka plan) elde ettin."
                        } else if (!wideOpen) {
                            false to "İpucu: Arka planı yumuşatmak için diyaframı f/1.4 – f/2.8 aralığına aç!"
                        } else {
                            false to "Arka plan bulanık ama pozlamayı ${if (evOffset > 0) "hızlı enstantane veya düşük ISO ile kıs" else "biraz aç"}."
                        }
                    }
                }
                feedbackMessage = won to msg
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("exposure_check_goal_btn")
        ) {
            Text(text = stringResource(R.string.exposure_check_goal))
        }

        feedbackMessage?.let { (won, msg) ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (won) HorizonEmerald.copy(alpha = 0.14f) else WarningGold.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, if (won) HorizonEmerald else WarningGold)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (won) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                        contentDescription = null,
                        tint = if (won) HorizonEmerald else WarningGold,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        // Virtual Lens & Sensor Size Comparison Simulator
        Spacer(modifier = Modifier.height(6.dp))
        VirtualLensCard()
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun VirtualLensCard() {
    val lenses = remember { listOf(24, 35, 50, 85, 135) }
    var selectedLensIdx by remember { mutableIntStateOf(1) } // 35mm
    val sensors = remember { listOf("Telefon 1/1.3\"", "APS-C", "Full Frame") }
    var selectedSensorIdx by remember { mutableIntStateOf(2) }
    val focalMm = lenses[selectedLensIdx]
    val zoomScale = when (focalMm) {
        24 -> 1.0f
        35 -> 1.24f
        50 -> 1.52f
        85 -> 2.05f
        else -> 2.6f
    }
    val sensorFactor = when (selectedSensorIdx) {
        0 -> "Geniş alan derinliği · Yüksek taşınabilirlik"
        1 -> "Dengeli bokeh · 1.5x kırpma çarpanı"
        else -> "En sığ alan derinliği · En düşük loş ışık kumlanması"
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.lens_sim_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(135.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_horizon_landscape),
                    contentDescription = stringResource(R.string.lens_sim_title),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                        .then(
                            Modifier.graphicsLayer {
                                scaleX = zoomScale
                                scaleY = zoomScale
                            }
                        )
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                ) {
                    Text(
                        text = "${focalMm}mm · ${sensors[selectedSensorIdx]}",
                        style = MaterialTheme.typography.labelSmall,
                        color = HorizonEmerald,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                lenses.forEachIndexed { idx, mm ->
                    FilterChip(
                        selected = selectedLensIdx == idx,
                        onClick = { selectedLensIdx = idx },
                        label = { Text("${mm}mm", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                sensors.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = selectedSensorIdx == idx,
                        onClick = { selectedSensorIdx = idx },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Text(
                text = when (focalMm) {
                    24 -> "24mm Geniş: Manzara ve dar mekânlarda güçlü derinlik hissi."
                    35 -> "35mm Sokak: İnsan gözüne yakın hikâye anlatımı ve çevresel portre."
                    50 -> "50mm Standart: Doğal perspektif, sıfıra yakın bozulma."
                    85 -> "85mm Portre: Yüz hatlarını dengeler ve arka planı sıkıştırır."
                    else -> "135mm Tele: Uzak özneler ve güçlü arka plan sıkıştırması."
                } + "\n$sensorFactor",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ChallengeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
        ),
        modifier = modifier
    )
}

@Composable
private fun MetricPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueText: String,
    value: Float,
    max: Float,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..max,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
