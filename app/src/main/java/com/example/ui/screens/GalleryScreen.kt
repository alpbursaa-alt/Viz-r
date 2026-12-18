package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BadgeEntity
import com.example.data.GalleryPhotoEntity
import com.example.domain.AiCritiqueResult
import com.example.domain.ExpertCritiqueReport
import com.example.sensors.AutoCorrector
import com.example.sensors.ExifExplainer
import com.example.sensors.ExifExplanation
import com.example.sensors.LevelZone
import com.example.sensors.PhotoQualityAnalyzer
import com.example.sensors.PhotoQualityReport
import com.example.sensors.classifyLevel
import com.example.ui.VizorUiState
import com.example.ui.components.PhotoAnalysisSheet
import com.example.ui.theme.HorizonEmerald
import com.example.ui.theme.TiltCoral
import com.example.ui.theme.WarningGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

private data class PickedPhotoAnalysis(
    val filePath: String,
    val correctedFilePath: String? = null,
    val report: PhotoQualityReport,
    val exif: ExifExplanation,
    val cloudAiNotice: String? = null,
    val expertReport: ExpertCritiqueReport? = null,
    val isRunningMl: Boolean = false,
    val isExistingSaved: Boolean = false
)

@Composable
fun GalleryScreen(
    uiState: VizorUiState,
    onSavePhotoEntity: (GalleryPhotoEntity, List<String>) -> Unit,
    onDeletePhoto: (GalleryPhotoEntity) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleHaptic: (Boolean) -> Unit,
    onToggleKvkkConsent: (Boolean) -> Unit,
    onRequestExpertCritique: suspend (File, String, String) -> AiCritiqueResult,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var compareSplit by remember { mutableFloatStateOf(0.5f) }
    var inspectedAnalysis by remember { mutableStateOf<PickedPhotoAnalysis?>(null) }
    var selectedTag by remember { mutableStateOf("after") }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val copiedFile = withContext(Dispatchers.IO) {
                    val dir = File(context.filesDir, "gallery").apply { mkdirs() }
                    val out = File(dir, "vizor_import_${System.currentTimeMillis()}.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(out).use { output -> input.copyTo(output) }
                    }
                    out
                }
                if (copiedFile.exists() && copiedFile.length() > 0L) {
                    val report = PhotoQualityAnalyzer.analyzeFile(copiedFile, 0f)
                    val exif = ExifExplainer.explainFile(copiedFile)
                    inspectedAnalysis = PickedPhotoAnalysis(
                        filePath = copiedFile.absolutePath,
                        report = report,
                        exif = exif,
                        isExistingSaved = false
                    )
                }
            }
        }
    }

    val beforePhoto = remember(uiState.galleryPhotos) {
        uiState.galleryPhotos.firstOrNull { it.tag == "before" } ?: uiState.galleryPhotos.getOrNull(1)
    }
    val afterPhoto = remember(uiState.galleryPhotos) {
        uiState.galleryPhotos.firstOrNull { it.tag == "after" } ?: uiState.galleryPhotos.firstOrNull()
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.gallery_title), style = MaterialTheme.typography.headlineMedium)
                        Text(stringResource(R.string.gallery_subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("gallery_pick_photo_btn")
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = stringResource(R.string.cd_pick_photo), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.gallery_pick_photo_btn), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // Stats Strip
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard("${uiState.completedCount}/${uiState.totalCount}", "Dersler", Modifier.weight(1f))
                    StatCard("${uiState.preferences.streakCount} gün", "Seri", Modifier.weight(1f))
                    StatCard("${uiState.badges.count { it.isUnlocked }}/${uiState.badges.size}", "Rozetler", Modifier.weight(1f))
                }
            }

            // Before / After Slider
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.gallery_compare_title), style = MaterialTheme.typography.titleLarge)
                    if (beforePhoto != null && afterPhoto != null && beforePhoto.id != afterPhoto.id) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Box(modifier = Modifier.fillMaxWidth().height(205.dp).clip(RoundedCornerShape(16.dp))) {
                                    AsyncImage(model = File(afterPhoto.filePath), contentDescription = "Sonra", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    AsyncImage(
                                        model = File(beforePhoto.filePath),
                                        contentDescription = "Önce",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().drawWithContent {
                                            clipRect(right = size.width * compareSplit) { this@drawWithContent.drawContent() }
                                        }
                                    )
                                    Surface(shape = RoundedCornerShape(999.dp), color = Color.Black.copy(alpha = 0.65f), modifier = Modifier.align(Alignment.TopStart).padding(8.dp)) {
                                        Text("Önce (${"%.1f".format(abs(beforePhoto.measuredTiltDeg))}°)", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                    }
                                    Surface(shape = RoundedCornerShape(999.dp), color = HorizonEmerald.copy(alpha = 0.85f), modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                                        Text("Sonra (${"%.1f".format(abs(afterPhoto.measuredTiltDeg))}°)", style = MaterialTheme.typography.labelSmall, color = Color(0xFF073121), modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                    }
                                }
                                Slider(value = compareSplit, onValueChange = { compareSplit = it }, modifier = Modifier.testTag("before_after_slider"))
                            }
                        }
                    } else {
                        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))) {
                            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(28.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(stringResource(R.string.gallery_compare_empty), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // Badges
            item { Text(stringResource(R.string.gallery_badges_title), style = MaterialTheme.typography.titleLarge) }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(uiState.badges, key = { it.id }) { badge -> BadgeCard(badge) }
                }
            }

            // Photos List
            item { Text(stringResource(R.string.gallery_photos_title), style = MaterialTheme.typography.titleLarge) }
            if (uiState.galleryPhotos.isEmpty()) {
                item {
                    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(stringResource(R.string.gallery_photos_empty), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                items(uiState.galleryPhotos, key = { it.id }) { photo ->
                    PhotoRowCard(
                        photo = photo,
                        onInspect = {
                            scope.launch {
                                val report = PhotoQualityAnalyzer.analyzeFile(File(photo.filePath), photo.measuredTiltDeg)
                                val exif = ExifExplainer.explainFile(File(photo.filePath))
                                inspectedAnalysis = PickedPhotoAnalysis(
                                    filePath = photo.filePath,
                                    correctedFilePath = photo.correctedFilePath.ifBlank { null },
                                    report = report,
                                    exif = exif,
                                    isExistingSaved = true
                                )
                            }
                        },
                        onDelete = { onDeletePhoto(photo) }
                    )
                }
            }

            // Preferences & KVKK
            item { Text(stringResource(R.string.gallery_settings_title), style = MaterialTheme.typography.titleLarge) }
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        SettingSwitchRow(stringResource(R.string.setting_dark_theme), uiState.preferences.darkTheme, onToggleDarkTheme, "switch_dark_theme")
                        SettingSwitchRow(stringResource(R.string.setting_sound), uiState.preferences.soundEnabled, onToggleSound, "switch_sound")
                        SettingSwitchRow(stringResource(R.string.setting_haptic), uiState.preferences.hapticEnabled, onToggleHaptic, "switch_haptic")
                        SettingSwitchRow(stringResource(R.string.setting_kvkk_consent), uiState.preferences.kvkkCloudConsent, onToggleKvkkConsent, "switch_kvkk_consent")
                    }
                }
            }
        }
    }

    inspectedAnalysis?.let { st ->
        PhotoAnalysisSheet(
            filePath = st.filePath,
            correctedFilePath = st.correctedFilePath,
            report = st.report,
            exif = st.exif,
            selectedTag = selectedTag,
            cloudAiNotice = st.cloudAiNotice,
            expertReport = st.expertReport,
            isRunningMl = st.isRunningMl,
            onSelectTag = { selectedTag = it },
            onAutoStraighten = {
                scope.launch {
                    val fixed = AutoCorrector.straightenPhoto(File(st.filePath), st.report.horizonTiltDeg, File(context.filesDir, "gallery"))
                    if (fixed != null) inspectedAnalysis = st.copy(correctedFilePath = fixed.absolutePath)
                }
            },
            onRequestCloudAi = {
                scope.launch {
                    inspectedAnalysis = st.copy(isRunningMl = true)
                    val res = onRequestExpertCritique(File(st.correctedFilePath ?: st.filePath), st.exif.technicalLine, st.report.toCompactSummary())
                    inspectedAnalysis = when (res) {
                        is AiCritiqueResult.Success -> st.copy(
                            cloudAiNotice = res.summaryText,
                            expertReport = res.expertReport,
                            isRunningMl = false
                        )
                        is AiCritiqueResult.Unavailable -> st.copy(
                            cloudAiNotice = res.notice,
                            isRunningMl = false
                        )
                    }
                }
            },
            onSave = {
                val entity = GalleryPhotoEntity(
                    filePath = st.filePath,
                    title = "Galeri Analizi",
                    measuredTiltDeg = st.report.horizonTiltDeg,
                    feedbackMessage = st.report.summaryFeedback,
                    category = "İçe Aktarım",
                    gridUsed = "Photo Picker",
                    tag = selectedTag,
                    overallScore = st.expertReport?.overallScore ?: st.report.overallScore,
                    sharpnessScore = st.report.sharpnessScore,
                    exposureScore = st.report.exposureScore,
                    compositionScore = st.report.compositionScore,
                    lightScore = st.report.lightScore,
                    colorScore = st.report.colorScore,
                    exifSummary = st.exif.technicalLine,
                    cropSuggestion = st.report.cropSuggestion,
                    aiCritique = st.cloudAiNotice.orEmpty(),
                    correctedFilePath = st.correctedFilePath.orEmpty()
                )
                onSavePhotoEntity(entity, st.report.detectedErrorKeys)
                inspectedAnalysis = null
            },
            onDismiss = { inspectedAnalysis = null },
            showSaveActions = !st.isExistingSaved
        )
    }
}

@Composable
private fun StatCard(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))) {
        Column(modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BadgeCard(badge: BadgeEntity) {
    val icon: ImageVector = when (badge.iconKey) {
        "level" -> Icons.Rounded.Straighten
        "school" -> Icons.Rounded.School
        "exposure" -> Icons.Rounded.Tune
        "grid" -> Icons.Rounded.GridOn
        "gallery" -> Icons.Rounded.PhotoLibrary
        "spot" -> Icons.Rounded.Place
        "trophy" -> Icons.Rounded.EmojiEvents
        else -> Icons.Rounded.AutoAwesome
    }
    val accent = if (badge.isUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier = Modifier.width(138.dp),
        shape = RoundedCornerShape(18.dp),
        color = if (badge.isUnlocked) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, if (badge.isUnlocked) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(modifier = Modifier.size(42.dp).clip(CircleShape).background(accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(if (badge.isUnlocked) icon else Icons.Rounded.Lock, contentDescription = stringResource(R.string.cd_badge_icon), tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(badge.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(badge.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PhotoRowCard(photo: GalleryPhotoEntity, onInspect: () -> Unit, onDelete: () -> Unit) {
    val zone = classifyLevel(abs(photo.measuredTiltDeg))
    val tiltColor = when (zone) {
        LevelZone.PERFECT -> HorizonEmerald
        LevelZone.ALMOST -> WarningGold
        LevelZone.TILTED -> TiltCoral
    }
    Surface(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClick = onInspect),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(model = File(photo.filePath), contentDescription = photo.title, contentScale = ContentScale.Crop, modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(photo.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (photo.overallScore > 0) {
                        Surface(shape = RoundedCornerShape(999.dp), color = tiltColor.copy(alpha = 0.16f)) {
                            Text("${photo.overallScore}", style = MaterialTheme.typography.labelSmall, color = tiltColor, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
                        }
                    }
                }
                Text(photo.feedbackMessage, style = MaterialTheme.typography.bodySmall, color = tiltColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${if (photo.tag == "before") "Önce" else "Sonra"} · ${photo.exifSummary.ifBlank { photo.gridUsed }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.gallery_delete_cd), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, testTag: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.testTag(testTag))
    }
}
