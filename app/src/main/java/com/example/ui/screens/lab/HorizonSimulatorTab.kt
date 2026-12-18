package com.example.ui.screens.lab

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.sensors.HorizonSensorController
import com.example.sensors.LevelZone
import com.example.sensors.classifyLevel
import com.example.ui.components.SpiritLevelOverlay
import com.example.ui.theme.HorizonEmerald
import com.example.ui.theme.TiltCoral
import com.example.ui.theme.WarningGold
import kotlin.math.abs
import kotlin.random.Random

private data class AngleGuide(
    val title: String,
    val pitchTag: String,
    val whenToUse: String
)

@Composable
fun HorizonSimulatorTab(
    onAchievePerfectLevel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sensorController = remember { HorizonSensorController(context) }
    val orientation by sensorController.state.collectAsStateWithLifecycle()

    var useSensor by remember { mutableStateOf(false) }
    var targetOffset by remember { mutableFloatStateOf(-7.5f) }
    var sliderTilt by remember { mutableFloatStateOf(0f) }
    var awardedThisRound by remember { mutableStateOf(false) }

    DisposableEffect(useSensor) {
        if (useSensor) sensorController.start() else sensorController.stop()
        onDispose { sensorController.stop() }
    }

    val combinedRoll = (targetOffset + if (useSensor && orientation.hasHardwareSensor) {
        orientation.rollDegrees
    } else {
        sliderTilt
    }).coerceIn(-25f, 25f)

    val zone = classifyLevel(abs(combinedRoll))
    val zoneColor = when (zone) {
        LevelZone.PERFECT -> HorizonEmerald
        LevelZone.ALMOST -> WarningGold
        LevelZone.TILTED -> TiltCoral
    }

    LaunchedEffect(zone) {
        if (zone == LevelZone.PERFECT && !awardedThisRound) {
            awardedThisRound = true
            onAchievePerfectLevel()
        }
    }

    val angleGuides = remember {
        listOf(
            AngleGuide("Göz Hizası", "0°", "Doğal, samimi ve gerçekçi anlatım. Günlük portre ve sokak çekimlerinin temelidir."),
            AngleGuide("Alçak Açı", "+20° yukarı", "Özneyi güçlü, anıtsal ve görkemli gösterir. Mimari ve kahraman portreleri için idealdir."),
            AngleGuide("Yüksek Açı", "-25° aşağı", "Özneyi daha küçük, savunmasız veya bağlam içinde düzenli gösterir."),
            AngleGuide("Kuş Bakışı", "-75° dik", "Yemek, masa düzeni (flatlay) ve geometrik şehir desenleri için mükemmeldir."),
            AngleGuide("Hollandalı Açı", "±15° eğim", "Bilinçli ufuk eğimi gerilim, dinamizm veya enerji katmak için kullanılır.")
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = stringResource(R.string.horizon_sim_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = stringResource(R.string.horizon_sim_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Interactive Landscape Frame
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color.Black)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_horizon_landscape),
                contentDescription = stringResource(R.string.horizon_sim_title),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationZ = combinedRoll
                        scaleX = 1.28f
                        scaleY = 1.28f
                    }
            )
            SpiritLevelOverlay(rollDegrees = combinedRoll)

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = zoneColor.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, zoneColor),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
            ) {
                Text(
                    text = if (zone == LevelZone.PERFECT) {
                        stringResource(R.string.horizon_sim_perfect)
                    } else if (combinedRoll > 0f) {
                        stringResource(R.string.level_tilt_right, "%.1f".format(abs(combinedRoll)))
                    } else {
                        stringResource(R.string.level_tilt_left, "%.1f".format(abs(combinedRoll)))
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = zoneColor,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }

        // Control Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.horizon_sim_slider_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${"%.1f".format(combinedRoll)}°",
                        style = MaterialTheme.typography.labelMedium,
                        color = zoneColor
                    )
                }

                Slider(
                    value = sliderTilt,
                    onValueChange = { sliderTilt = it },
                    valueRange = -18f..18f,
                    enabled = !useSensor,
                    colors = SliderDefaults.colors(
                        thumbColor = zoneColor,
                        activeTrackColor = zoneColor
                    ),
                    modifier = Modifier.testTag("horizon_sim_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.ScreenRotation,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.horizon_sim_sensor_toggle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Switch(
                        checked = useSensor,
                        onCheckedChange = { useSensor = it },
                        enabled = orientation.hasHardwareSensor
                    )
                }

                Button(
                    onClick = {
                        val sign = if (Random.nextBoolean()) 1f else -1f
                        targetOffset = sign * (Random.nextFloat() * 9f + 4f)
                        sliderTilt = 0f
                        awardedThisRound = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("horizon_sim_reset_btn")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.horizon_sim_reset))
                }
            }
        }

        // Camera Angles Guide
        Text(
            text = stringResource(R.string.horizon_sim_angles_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        angleGuides.forEach { guide ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = guide.pitchTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = guide.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = guide.whenToUse,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}
