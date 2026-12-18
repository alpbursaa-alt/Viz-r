package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.camera2.CaptureRequest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.GalleryPhotoEntity
import com.example.data.UserPreferences
import com.example.domain.AiCritiqueResult
import com.example.domain.ExpertCritiqueReport
import com.example.sensors.AutoCorrector
import com.example.sensors.CameraAngleKind
import com.example.sensors.ExifExplainer
import com.example.sensors.ExifExplanation
import com.example.sensors.FeedbackHelper
import com.example.sensors.HorizonSensorController
import com.example.sensors.LevelZone
import com.example.sensors.LiveCoachAnalyzer
import com.example.sensors.LiveCoachTelemetry
import com.example.sensors.PhotoQualityAnalyzer
import com.example.sensors.PhotoQualityReport
import com.example.sensors.classifyLevel
import com.example.sensors.detectCameraAngle
import com.example.ui.components.CompositionGridOverlay
import com.example.ui.components.FocusPeakingOverlay
import com.example.ui.components.GridOverlayType
import com.example.ui.components.LiveHistogramHud
import com.example.ui.components.PhotoAnalysisSheet
import com.example.ui.components.SpiritLevelOverlay
import com.example.ui.components.ZebraOverexposureOverlay
import com.example.ui.theme.HorizonEmerald
import com.example.ui.theme.TiltCoral
import com.example.ui.theme.WarningGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors
import kotlin.math.abs

private data class CameraCaptureState(
    val filePath: String,
    val correctedFilePath: String? = null,
    val report: PhotoQualityReport,
    val exif: ExifExplanation,
    val angleLabel: String,
    val cloudAiNotice: String? = null,
    val expertReport: ExpertCritiqueReport? = null,
    val isRunningMl: Boolean = false
)

@OptIn(ExperimentalCamera2Interop::class)
@Composable
fun CameraLevelScreen(
    preferences: UserPreferences,
    onToggleSound: (Boolean) -> Unit,
    onToggleHaptic: (Boolean) -> Unit,
    onToggleCoach: (Boolean) -> Unit,
    onSelectGrid: (String) -> Unit,
    onRequestExpertCritique: suspend (File, String, String) -> AiCritiqueResult,
    onSavePhotoEntity: (GalleryPhotoEntity, List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    var captureState by remember { mutableStateOf<CameraCaptureState?>(null) }
    var selectedTag by remember { mutableStateOf("after") }
    var manualSimRoll by remember { mutableFloatStateOf(0f) }

    // Pro Camera Controls
    var isProMode by remember { mutableStateOf(false) }
    var showHistogram by remember { mutableStateOf(true) }
    var showZebra by remember { mutableStateOf(false) }
    var showPeaking by remember { mutableStateOf(false) }
    var proIso by remember { mutableIntStateOf(400) }
    var proShutterIdx by remember { mutableIntStateOf(3) } // 1/125s
    val shutterNs = remember { listOf(1_000_000_000L / 1000, 1_000_000_000L / 500, 1_000_000_000L / 250, 1_000_000_000L / 125, 1_000_000_000L / 60, 1_000_000_000L / 30, 1_000_000_000L / 8) }
    val shutterLabels = remember { listOf("1/1000", "1/500", "1/250", "1/125", "1/60", "1/30", "1/8") }
    var proFocusDist by remember { mutableFloatStateOf(0f) }

    var coachTelemetry by remember { mutableStateOf(LiveCoachTelemetry()) }

    val gridType = GridOverlayType.fromKey(preferences.selectedGrid)
    val sensorController = remember { HorizonSensorController(context) }
    val feedbackHelper = remember { FeedbackHelper(context) }
    val orientation by sensorController.state.collectAsStateWithLifecycle()

    DisposableEffect(lifecycleOwner) {
        sensorController.start()
        onDispose {
            sensorController.stop()
            feedbackHelper.release()
            analysisExecutor.shutdown()
        }
    }

    val effectiveRoll = if (orientation.hasHardwareSensor) orientation.rollDegrees else manualSimRoll
    val zone = classifyLevel(abs(effectiveRoll))
    var prevZone by remember { mutableStateOf(LevelZone.TILTED) }

    LaunchedEffect(zone) {
        if (zone == LevelZone.PERFECT && prevZone != LevelZone.PERFECT) {
            feedbackHelper.triggerLevelLock(preferences.soundEnabled, preferences.hapticEnabled)
        }
        prevZone = zone
    }

    val angleKind = detectCameraAngle(orientation.pitchDegrees, effectiveRoll)
    val angleLabel = when (angleKind) {
        CameraAngleKind.EYE_LEVEL -> stringResource(R.string.camera_angle_eye)
        CameraAngleKind.LOW_ANGLE -> stringResource(R.string.camera_angle_low)
        CameraAngleKind.HIGH_ANGLE -> stringResource(R.string.camera_angle_high)
        CameraAngleKind.BIRDS_EYE -> stringResource(R.string.camera_angle_birds)
        CameraAngleKind.DUTCH_ANGLE -> stringResource(R.string.camera_angle_dutch)
    }

    val statusText = when {
        zone == LevelZone.PERFECT -> stringResource(R.string.level_perfect, "%.1f".format(abs(effectiveRoll)))
        zone == LevelZone.ALMOST -> stringResource(R.string.level_almost, "%.1f".format(abs(effectiveRoll)))
        effectiveRoll > 0f -> stringResource(R.string.level_tilt_right, "%.1f".format(abs(effectiveRoll)))
        else -> stringResource(R.string.level_tilt_left, "%.1f".format(abs(effectiveRoll)))
    }
    val statusColor = when (zone) {
        LevelZone.PERFECT -> HorizonEmerald
        LevelZone.ALMOST -> WarningGold
        LevelZone.TILTED -> TiltCoral
    }

    val nextGrid: () -> Unit = {
        val list = GridOverlayType.entries
        val next = list[(list.indexOf(gridType) + 1) % list.size]
        onSelectGrid(next.key)
    }
    val gridLabel = when (gridType) {
        GridOverlayType.OFF -> stringResource(R.string.grid_off)
        GridOverlayType.THIRDS -> stringResource(R.string.grid_thirds)
        GridOverlayType.GOLDEN -> stringResource(R.string.grid_spiral)
        GridOverlayType.DIAGONAL -> stringResource(R.string.grid_diagonal)
    }

    val triggerCapture: () -> Unit = {
        if (!isCapturing) {
            isCapturing = true
            feedbackHelper.triggerShutterTick(preferences.hapticEnabled)
            val galleryDir = File(context.filesDir, "gallery").apply { mkdirs() }
            val photoFile = File(galleryDir, "vizor_${System.currentTimeMillis()}.jpg")

            val finishAnalysis: (Boolean) -> Unit = { isFallback ->
                scope.launch {
                    val report = PhotoQualityAnalyzer.analyzeFile(photoFile, effectiveRoll)
                    val exif = if (isFallback) {
                        ExifExplainer.explainValues(
                            fNumber = 1.8f,
                            exposureTimeSec = 1.0 / 125.0,
                            iso = proIso,
                            focalLengthMm = 26f,
                            cameraModel = "Simülasyon Vizör"
                        )
                    } else {
                        ExifExplainer.explainFile(photoFile)
                    }
                    captureState = CameraCaptureState(
                        filePath = photoFile.absolutePath,
                        report = report,
                        exif = exif,
                        angleLabel = angleLabel
                    )
                    isCapturing = false
                }
            }

            val cap = imageCapture
            if (hasCameraPermission && cap != null) {
                val outOpts = ImageCapture.OutputFileOptions.Builder(photoFile).build()
                cap.takePicture(
                    outOpts,
                    ContextCompat.getMainExecutor(context),
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) = finishAnalysis(false)
                        override fun onError(exception: ImageCaptureException) {
                            scope.launch {
                                saveFallbackSampleCapture(context, photoFile, effectiveRoll)
                                finishAnalysis(true)
                            }
                        }
                    }
                )
            } else {
                scope.launch {
                    saveFallbackSampleCapture(context, photoFile, effectiveRoll)
                    finishAnalysis(true)
                }
            }
        }
    }

    // Rebind CameraX whenever lens/pro manual controls change
    var boundPreviewView by remember { mutableStateOf<PreviewView?>(null) }
    LaunchedEffect(hasCameraPermission, lensFacing, isProMode, proIso, proShutterIdx, proFocusDist, boundPreviewView) {
        val pv = boundPreviewView ?: return@LaunchedEffect
        if (!hasCameraPermission) return@LaunchedEffect
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            runCatching {
                val provider = providerFuture.get()
                val previewBuilder = Preview.Builder()
                val captureBuilder = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)

                if (isProMode) {
                    val pExt = Camera2Interop.Extender(previewBuilder)
                    val cExt = Camera2Interop.Extender(captureBuilder)
                    val exposureNs = shutterNs[proShutterIdx]
                    pExt.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
                    pExt.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, proIso)
                    pExt.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, exposureNs)
                    cExt.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
                    cExt.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, proIso)
                    cExt.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, exposureNs)
                    if (proFocusDist > 0.05f) {
                        pExt.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
                        pExt.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, proFocusDist * 6f)
                        cExt.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
                        cExt.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, proFocusDist * 6f)
                    }
                }

                val preview = previewBuilder.build().also { it.surfaceProvider = pv.surfaceProvider }
                val capture = captureBuilder.build()
                imageCapture = capture

                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also {
                        it.setAnalyzer(
                            analysisExecutor,
                            LiveCoachAnalyzer(
                                rollProvider = { effectiveRoll },
                                onTelemetry = { t -> coachTelemetry = t }
                            )
                        )
                    }

                val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, selector, preview, capture, analysis)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D10))
    ) {
        if (hasCameraPermission) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        boundPreviewView = this
                    }
                }
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.img_horizon_landscape),
                contentDescription = stringResource(R.string.camera_sensor_fallback),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationZ = effectiveRoll
                        scaleX = 1.18f
                        scaleY = 1.18f
                    }
            )
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
        }

        CompositionGridOverlay(gridType = gridType)
        if (isProMode && showZebra) ZebraOverexposureOverlay(coachTelemetry.overexposedRatio)
        if (isProMode && showPeaking) FocusPeakingOverlay(coachTelemetry.focusPeakingScore)
        SpiritLevelOverlay(rollDegrees = effectiveRoll)

        // Top Minimal Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = nextGrid)
                    .testTag("camera_grid_toggle"),
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.62f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.GridOn, contentDescription = stringResource(R.string.camera_grid_cd), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(gridLabel, style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }

            // OTO / PRO toggle pill
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { isProMode = !isProMode }
                    .testTag("camera_pro_toggle"),
                shape = RoundedCornerShape(999.dp),
                color = if (isProMode) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.62f),
                border = BorderStroke(1.dp, if (isProMode) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.22f))
            ) {
                Text(
                    text = if (isProMode) stringResource(R.string.camera_mode_pro) else stringResource(R.string.camera_mode_auto),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isProMode) Color.Black else Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onToggleCoach(!preferences.coachEnabled) }, modifier = Modifier.testTag("camera_coach_toggle")) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = stringResource(R.string.camera_toggle_coach), tint = if (preferences.coachEnabled) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.55f))
                }
                IconButton(onClick = { onToggleSound(!preferences.soundEnabled) }) {
                    Icon(
                        if (preferences.soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = stringResource(R.string.camera_sound_cd),
                        tint = if (preferences.soundEnabled) HorizonEmerald else Color.White.copy(alpha = 0.55f)
                    )
                }
                IconButton(onClick = { onToggleHaptic(!preferences.hapticEnabled) }) {
                    Icon(Icons.Rounded.Vibration, contentDescription = stringResource(R.string.camera_haptic_cd), tint = if (preferences.hapticEnabled) HorizonEmerald else Color.White.copy(alpha = 0.55f))
                }
            }
        }

        // Live Histogram (Pro Mode)
        if (isProMode && showHistogram) {
            LiveHistogramHud(
                bins = coachTelemetry.histogramBins,
                overexposedRatio = coachTelemetry.overexposedRatio,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 68.dp, end = 12.dp)
            )
        }

        // Permission Rationale Banner
        AnimatedVisibility(
            visible = !hasCameraPermission,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 74.dp, start = 16.dp, end = 16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF0D1014).copy(alpha = 0.9f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(stringResource(R.string.camera_permission_title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(stringResource(R.string.camera_permission_rationale), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.88f))
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }, modifier = Modifier.testTag("camera_grant_permission_btn")) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.camera_permission_grant))
                    }
                }
            }
        }

        // Bottom Controls + Live Coach Hint + Pro Sliders
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.72f))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Instant Composition Coach Pill
            if (preferences.coachEnabled) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF141920).copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (hasCameraPermission) coachTelemetry.suggestion else "$angleLabel · $statusText",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }

            // Pro Manual Controls Drawer
            AnimatedVisibility(visible = isProMode) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = showHistogram,
                            onClick = { showHistogram = !showHistogram },
                            label = { Text(stringResource(R.string.camera_toggle_histogram), style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = Color.Black)
                        )
                        FilterChip(
                            selected = showZebra,
                            onClick = { showZebra = !showZebra },
                            label = { Text(stringResource(R.string.camera_toggle_zebra), style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = TiltCoral, selectedLabelColor = Color.White)
                        )
                        FilterChip(
                            selected = showPeaking,
                            onClick = { showPeaking = !showPeaking },
                            label = { Text(stringResource(R.string.camera_toggle_peaking), style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = HorizonEmerald, selectedLabelColor = Color.Black)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("ISO $proIso", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.width(68.dp))
                        Slider(value = proIso.toFloat(), onValueChange = { proIso = (it / 100f).toInt().coerceAtLeast(1) * 100 }, valueRange = 100f..3200f, modifier = Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(shutterLabels[proShutterIdx], style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.width(68.dp))
                        Slider(value = proShutterIdx.toFloat(), onValueChange = { proShutterIdx = it.toInt() }, valueRange = 0f..(shutterNs.size - 1).toFloat(), modifier = Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (proFocusDist <= 0.05f) "AF" else "MF ${(proFocusDist * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.width(68.dp))
                        Slider(value = proFocusDist, onValueChange = { proFocusDist = it }, valueRange = 0f..1f, modifier = Modifier.weight(1f))
                    }
                }
            }

            // Live Tilt Pill + fallback slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColor.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, statusColor)
                ) {
                    Text(statusText, style = MaterialTheme.typography.labelMedium, color = statusColor, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                }
            }
            if (!orientation.hasHardwareSensor) {
                Slider(value = manualSimRoll, onValueChange = { manualSimRoll = it }, valueRange = -20f..20f, modifier = Modifier.fillMaxWidth())
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.size(48.dp))
                Box(
                    modifier = Modifier
                        .size(74.dp)
                        .clip(CircleShape)
                        .border(3.5.dp, statusColor, CircleShape)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(if (isCapturing) Color.Gray else Color.White)
                        .clickable(enabled = !isCapturing, onClick = triggerCapture)
                        .testTag("camera_shutter_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (zone == LevelZone.PERFECT) {
                        Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.camera_shutter_cd), tint = Color(0xFF073121), modifier = Modifier.size(28.dp))
                    }
                }
                IconButton(
                    onClick = { lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK },
                    modifier = Modifier.testTag("camera_flip_button")
                ) {
                    Icon(Icons.Rounded.FlipCameraAndroid, contentDescription = stringResource(R.string.camera_flip_cd), tint = Color.White, modifier = Modifier.size(28.dp))
                }
            }
        }
    }

    // Full 5-Criteria Photo Analysis Sheet
    captureState?.let { st ->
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
                    val fixed = AutoCorrector.straightenPhoto(
                        sourceFile = File(st.filePath),
                        tiltDegrees = st.report.horizonTiltDeg,
                        outputDir = File(context.filesDir, "gallery")
                    )
                    if (fixed != null) {
                        captureState = st.copy(correctedFilePath = fixed.absolutePath)
                    }
                }
            },
            onRequestCloudAi = {
                scope.launch {
                    captureState = st.copy(isRunningMl = true)
                    val res = onRequestExpertCritique(
                        File(st.correctedFilePath ?: st.filePath),
                        st.exif.technicalLine,
                        st.report.toCompactSummary()
                    )
                    captureState = when (res) {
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
                    title = "Pratik (${st.angleLabel})",
                    measuredTiltDeg = st.report.horizonTiltDeg,
                    feedbackMessage = st.report.summaryFeedback,
                    category = st.angleLabel,
                    gridUsed = gridLabel,
                    tag = selectedTag,
                    overallScore = st.report.overallScore,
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
                captureState = null
            },
            onDismiss = {
                runCatching { File(st.filePath).delete() }
                st.correctedFilePath?.let { runCatching { File(it).delete() } }
                captureState = null
            }
        )
    }
}

private suspend fun saveFallbackSampleCapture(
    context: android.content.Context,
    outFile: File,
    tiltDeg: Float
) = withContext(Dispatchers.IO) {
    val src = BitmapFactory.decodeResource(context.resources, R.drawable.img_horizon_landscape)
    val rotated = Bitmap.createBitmap(
        src,
        0,
        0,
        src.width,
        src.height,
        android.graphics.Matrix().apply { postRotate(tiltDeg) },
        true
    )
    FileOutputStream(outFile).use { fos -> rotated.compress(Bitmap.CompressFormat.JPEG, 88, fos) }
    if (rotated != src) rotated.recycle()
    src.recycle()
}
