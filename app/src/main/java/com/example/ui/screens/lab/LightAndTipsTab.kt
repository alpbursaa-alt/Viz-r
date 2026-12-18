package com.example.ui.screens.lab

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.PhotoSpotEntity
import com.example.sensors.SolarHelper
import com.example.ui.theme.HorizonEmerald
import kotlin.math.sin

private data class LightDirectionTip(val title: String, val effect: String)
private data class QuickTipCard(val title: String, val tip: String)

@Composable
fun LightAndTipsTab(
    spots: List<PhotoSpotEntity>,
    onAddSpot: (name: String, lightPhase: String, notes: String, lat: Double?, lon: Double?) -> Unit,
    onDeleteSpot: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hourFloat by remember { mutableFloatStateOf(17.5f) }
    var latitude by remember { mutableDoubleStateOf(41.01) }
    var longitude by remember { mutableDoubleStateOf(28.97) }
    var hasUserLocation by remember { mutableStateOf(false) }
    var locationNote by remember { mutableStateOf("Varsayılan enlem: 41.0°K (İstanbul)") }
    var weatherIdx by remember { mutableIntStateOf(0) }
    var showAddSpotDialog by remember { mutableStateOf(false) }

    val weatherLabels = listOf("Güneşli", "Bulutlu", "Sisli", "Yağmurlu")
    val weatherAdvice = listOf(
        "Altın saatlerde güçlü yan ışık ve uzun gölgeler yakala; öğlen açık alanda gölge ara.",
        "Bulutlu gökyüzü dev bir softbox gibidir! Portre ve makro çekimleri için en dengeli yumuşak ışık.",
        "Sis derinlik katmanlarını ayırır; ön plana koyu bir ağaç veya sokak lambası yerleştir.",
        "Islak asfalt ve cam yansımalarını kullan; neon ve sıcak sokak lambaları dramatik kontrast verir."
    )

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val loc = runCatching {
                lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                    ?: lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            }.getOrNull()
            if (loc != null) {
                latitude = loc.latitude
                longitude = loc.longitude
                hasUserLocation = true
                locationNote = "Konum: ${"%.2f".format(latitude)}°, ${"%.2f".format(longitude)}°"
            } else {
                locationNote = "Konum alınamadı; 41.0°K kullanılıyor."
            }
        } else {
            locationNote = context.getString(R.string.light_location_denied)
        }
    }

    val solar = remember(hourFloat, latitude) { SolarHelper.estimateForHour(hourFloat, latitude) }
    val skyColors = remember(solar.altitudeDeg) {
        when {
            solar.altitudeDeg < -6f -> listOf(Color(0xFF060B18), Color(0xFF101930))
            solar.altitudeDeg < 0f -> listOf(Color(0xFF10224A), Color(0xFF3E4A7B), Color(0xFFEA8A55))
            solar.altitudeDeg < 14f -> listOf(Color(0xFF3D5C90), Color(0xFFE08C45), Color(0xFFF6C26B))
            else -> listOf(Color(0xFF2B6CB0), Color(0xFF63B3ED), Color(0xFFBEE3F8))
        }
    }

    val formattedTime = "%02d:%02d".format(
        hourFloat.toInt().coerceIn(0, 23),
        ((hourFloat - hourFloat.toInt()) * 60).toInt().coerceIn(0, 59)
    )

    val lightDirections = remember {
        listOf(
            LightDirectionTip("Ön Işık", "Gölgeleri azaltır, renkleri düz ve canlı gösterir."),
            LightDirectionTip("Yan Işık", "Doku, hacim ve dramatik kontrast yaratır."),
            LightDirectionTip("Arka Işık", "Kenar parıltısı (rim light) ve güçlü duygu üretir."),
            LightDirectionTip("Siluet", "Parlak arka plana pozlama yaparak özneyi koyu forma indirger.")
        )
    }

    val quickTips = remember {
        listOf(
            QuickTipCard("Odak ve AE/AF Kilidi", "Parlak sahnede ekrana uzun basarak odak ve pozlamayı kilitle."),
            QuickTipCard("Beyaz Dengesi", "Floresan yeşilimsi, akkor sıcak sarımsı ton verir; ten rengini dengele."),
            QuickTipCard("HDR Kullanımı", "Gölge ve parlak gökyüzü aynı karedeyse HDR aç."),
            QuickTipCard("Tür Bazlı İpuçları", "Portre: göz hizası · Manzara: düz ufuk · Ürün: yumuşak yan ışık · Gece: sabit tutma.")
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(stringResource(R.string.light_title), style = MaterialTheme.typography.titleLarge)

        // Sky & Sun Arc Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.verticalGradient(skyColors))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val horizonY = h * 0.78f
                drawRect(Color(0xFF0D1014).copy(alpha = 0.72f), Offset(0f, horizonY), androidx.compose.ui.geometry.Size(w, h - horizonY))
                val arcPath = Path()
                for (i in 0..40) {
                    val t = i / 40f
                    val ang = Math.PI * (1f - t)
                    val px = w * (0.1f + 0.8f * t)
                    val py = horizonY - (sin(ang).toFloat() * h * 0.56f)
                    if (i == 0) arcPath.moveTo(px, py) else arcPath.lineTo(px, py)
                }
                drawPath(arcPath, Color.White.copy(alpha = 0.35f), style = Stroke(1.5.dp.toPx()))
                val dayProgress = ((hourFloat - 5f) / 14f).coerceIn(0f, 1f)
                val sunAngle = Math.PI * (1f - dayProgress)
                val sunX = w * (0.1f + 0.8f * dayProgress)
                val sunY = if (solar.altitudeDeg >= -8f) horizonY - (sin(sunAngle).toFloat() * h * 0.56f) else h * 0.25f
                val sunGlow = if (solar.altitudeDeg < 0f) Color(0xFFBFD7FF) else Color(0xFFFFD166)
                drawCircle(sunGlow.copy(alpha = 0.3f), 26.dp.toPx(), Offset(sunX, sunY))
                drawCircle(sunGlow, 11.dp.toPx(), Offset(sunX, sunY))
            }
            Column(modifier = Modifier.align(Alignment.TopStart).padding(14.dp)) {
                Text(formattedTime, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                Text("${solar.phaseTitle} · ${solar.colorTempKelvin}K", style = MaterialTheme.typography.labelMedium, color = Color(0xFFFFE5B4))
            }
            Text("Güneş: ${"%.0f".format(solar.altitudeDeg)}°", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp))
        }

        // Hour Slider & Location Button
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.light_hour_label), style = MaterialTheme.typography.titleSmall)
                    Text(solar.lightQuality, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Slider(value = hourFloat, onValueChange = { hourFloat = it }, valueRange = 0f..23.75f, modifier = Modifier.testTag("light_hour_slider"))
                Text(solar.advice, style = MaterialTheme.typography.bodySmall)
                Button(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
                            val loc = runCatching { lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) ?: lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull()
                            if (loc != null) {
                                latitude = loc.latitude
                                longitude = loc.longitude
                                hasUserLocation = true
                                locationNote = "Konum: ${"%.2f".format(latitude)}°, ${"%.2f".format(longitude)}°"
                            }
                        } else {
                            locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.light_location_btn))
                }
                Text(locationNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Weather Advice Section
        Text(stringResource(R.string.weather_tips_title), style = MaterialTheme.typography.titleMedium)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            weatherLabels.forEachIndexed { idx, label ->
                FilterChip(
                    selected = weatherIdx == idx,
                    onClick = { weatherIdx = idx },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)) {
            Text(weatherAdvice[weatherIdx], style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
        }

        // Personal Photo Spots (Room-backed)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.spots_section_title), style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = { showAddSpotDialog = true }, modifier = Modifier.testTag("add_spot_button")) {
                Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.spots_add_btn), style = MaterialTheme.typography.labelSmall)
            }
        }
        if (spots.isEmpty()) {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)) {
                Text(stringResource(R.string.spots_empty), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(14.dp))
            }
        } else {
            spots.forEach { spot ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(spot.name, style = MaterialTheme.typography.titleSmall)
                            Text("${spot.bestLightPhase} · ${spot.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDeleteSpot(spot.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_spot))
                        }
                    }
                }
            }
        }

        // Light directions + quick tips
        Text(stringResource(R.string.light_direction_title), style = MaterialTheme.typography.titleMedium)
        lightDirections.forEach { dir ->
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(dir.title, style = MaterialTheme.typography.titleSmall)
                        Text(dir.effect, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Text(stringResource(R.string.tips_section_title), style = MaterialTheme.typography.titleMedium)
        quickTips.forEach { item ->
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = HorizonEmerald, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(item.title, style = MaterialTheme.typography.titleSmall)
                        Text(item.tip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }

    if (showAddSpotDialog) {
        var name by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddSpotDialog = false },
            title = { Text(stringResource(R.string.spots_add_btn)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.spots_name_hint)) }, singleLine = true)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(stringResource(R.string.spots_note_hint)) })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onAddSpot(
                                name,
                                solar.phaseTitle,
                                note.ifBlank { solar.advice },
                                if (hasUserLocation) latitude else null,
                                if (hasUserLocation) longitude else null
                            )
                            showAddSpotDialog = false
                        }
                    }
                ) { Text(stringResource(R.string.spots_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showAddSpotDialog = false }) { Text(stringResource(R.string.btn_back)) }
            }
        )
    }
}
