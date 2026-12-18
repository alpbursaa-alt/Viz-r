package com.example.ui.screens.lab

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Sailing
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.CompositionGridOverlay
import com.example.ui.components.GridOverlayType
import com.example.ui.theme.HorizonEmerald
import com.example.ui.theme.TiltCoral
import com.example.ui.theme.WarningGold
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class CompRule(val label: String, val grid: GridOverlayType, val tip: String) {
    THIRDS(
        "Üçler Kuralı",
        GridOverlayType.THIRDS,
        "Tekneyi dört kesişim noktasından birine yerleştirerek doğal denge kur."
    ),
    GOLDEN(
        "Altın Oran",
        GridOverlayType.GOLDEN,
        "Altın spiralin merkez noktasına yaklaşarak gözü yumuşakça özneye çek."
    ),
    SYMMETRY(
        "Simetri",
        GridOverlayType.THIRDS,
        "Durgun yansıma karesinde tekneyi tam dikey merkeze (x=0.5) oturt."
    ),
    LEADING(
        "Öncü Çizgiler",
        GridOverlayType.DIAGONAL,
        "Sol kıyı şeridi sağ üst bölgeye doğru akar; tekneyi diyagonal bitişe koy."
    ),
    NEGATIVE(
        "Negatif Alan",
        GridOverlayType.OFF,
        "Geniş sakin göl yüzeyini vurgulamak için özneyi köşe/kenar bölgesine taşı."
    )
}

@Composable
fun CompositionSimulatorTab(
    onHighScoreAchieved: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeRule by remember { mutableStateOf(CompRule.THIRDS) }
    var subjectX by remember { mutableFloatStateOf(0.5f) } // Normalized 0..1
    var subjectY by remember { mutableFloatStateOf(0.5f) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    var awarded by remember { mutableStateOf(false) }

    val (score, explanation) = remember(activeRule, subjectX, subjectY) {
        scorePlacement(activeRule, subjectX, subjectY)
    }
    val scoreColor = when {
        score >= 85 -> HorizonEmerald
        score >= 60 -> WarningGold
        else -> TiltCoral
    }

    LaunchedEffect(score) {
        if (score >= 85 && !awarded) {
            awarded = true
            onHighScoreAchieved()
        }
    }

    val draggableDesc = stringResource(R.string.cd_draggable_subject)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.comp_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = stringResource(R.string.comp_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(CompRule.entries) { rule ->
                FilterChip(
                    selected = activeRule == rule,
                    onClick = { activeRule = rule },
                    label = { Text(rule.label, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        }

        // Interactive Drag Backdrop
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color.Black)
                .onSizeChanged { canvasSize = it }
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val w = canvasSize.width.coerceAtLeast(1).toFloat()
                        val h = canvasSize.height.coerceAtLeast(1).toFloat()
                        subjectX = (subjectX + dragAmount.x / w).coerceIn(0.08f, 0.92f)
                        subjectY = (subjectY + dragAmount.y / h).coerceIn(0.14f, 0.88f)
                    }
                }
                .testTag("composition_canvas")
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_scene_composition_bg),
                contentDescription = stringResource(R.string.comp_title),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            CompositionGridOverlay(gridType = activeRule.grid)

            // Subtle target hint rings for visual guidance
            Canvas(modifier = Modifier.fillMaxSize()) {
                val targets = when (activeRule) {
                    CompRule.THIRDS -> listOf(
                        Offset(size.width / 3f, size.height / 3f),
                        Offset(size.width * 2f / 3f, size.height / 3f),
                        Offset(size.width / 3f, size.height * 2f / 3f),
                        Offset(size.width * 2f / 3f, size.height * 2f / 3f)
                    )
                    CompRule.GOLDEN -> listOf(
                        Offset(size.width * 0.62f, size.height * 0.50f),
                        Offset(size.width * 0.38f, size.height * 0.38f)
                    )
                    CompRule.SYMMETRY -> listOf(Offset(size.width * 0.5f, size.height * 0.52f))
                    CompRule.LEADING -> listOf(Offset(size.width * 0.68f, size.height * 0.52f))
                    CompRule.NEGATIVE -> listOf(
                        Offset(size.width * 0.22f, size.height * 0.72f),
                        Offset(size.width * 0.78f, size.height * 0.72f)
                    )
                }
                targets.forEach { t ->
                    drawCircle(
                        color = HorizonEmerald.copy(alpha = 0.28f),
                        radius = 18.dp.toPx(),
                        center = t
                    )
                }
            }

            // Draggable Boat Subject
            val offsetX = (subjectX * canvasSize.width - 26f * 2.5f).roundToInt()
            val offsetY = (subjectY * canvasSize.height - 26f * 2.5f).roundToInt()
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (subjectX * canvasSize.width).roundToInt() - 28.dp.roundToPx(),
                            (subjectY * canvasSize.height).roundToInt() - 28.dp.roundToPx()
                        )
                    }
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0D1014).copy(alpha = 0.85f))
                    .semantics { contentDescription = draggableDesc },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sailing,
                    contentDescription = draggableDesc,
                    tint = scoreColor,
                    modifier = Modifier.size(30.dp)
                )
            }
            @Suppress("UNUSED_VARIABLE")
            val unused = offsetX + offsetY
        }

        // Live Score Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.2.dp, scoreColor.copy(alpha = 0.65f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(scoreColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$score",
                        style = MaterialTheme.typography.headlineSmall,
                        color = scoreColor
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${activeRule.label} · ${stringResource(R.string.comp_score_label)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = scoreColor
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = explanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        ) {
            Text(
                text = "İpucu: ${activeRule.tip}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(14.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

private fun scorePlacement(rule: CompRule, x: Float, y: Float): Pair<Int, String> {
    return when (rule) {
        CompRule.THIRDS -> {
            val points = listOf(0.333f to 0.333f, 0.667f to 0.333f, 0.333f to 0.667f, 0.667f to 0.667f)
            val dist = points.minOf { (px, py) -> hypot(x - px, y - py) }
            val s = (100 - dist * 210f).roundToInt().coerceIn(25, 100)
            val msg = when {
                s >= 85 -> "Mükemmel! Tekne güçlü kesişim noktalarından birinde, göz rahatça dengeleniyor."
                s >= 60 -> "İyi denge, ancak tekneyi çizgi kesişimine biraz daha yaklaştırırsan etki artar."
                else -> "Özneyi tam merkeze ya da kenara koymak yerine 3×3 kesişim noktalarına taşı."
            }
            s to msg
        }
        CompRule.GOLDEN -> {
            val dist = minOf(hypot(x - 0.62f, y - 0.50f), hypot(x - 0.38f, y - 0.38f))
            val s = (100 - dist * 210f).roundToInt().coerceIn(25, 100)
            val msg = if (s >= 85) {
                "Harika altın oran yerleşimi! Göz spiral boyunca doğal olarak tekneye akıyor."
            } else {
                "Tekneyi altın spiralin kıvrıldığı iç odak noktasına doğru sürükle."
            }
            s to msg
        }
        CompRule.SYMMETRY -> {
            val dist = abs(x - 0.5f)
            val s = (100 - dist * 200f).roundToInt().coerceIn(30, 100)
            val msg = if (s >= 85) {
                "Kusursuz simetri! Ayna yansımasıyla dingin ve dengeli bir kare oluştu."
            } else {
                "Simetrik etki için tekneyi dikey orta çizgiye (x=50%) yaklaştır."
            }
            s to msg
        }
        CompRule.LEADING -> {
            val dist = hypot(x - 0.68f, y - 0.52f)
            val s = (100 - dist * 190f).roundToInt().coerceIn(30, 100)
            val msg = if (s >= 85) {
                "Güçlü öncü çizgi! Kıyı şeridi izleyicinin gözünü doğrudan tekneye taşıyor."
            } else {
                "Kıyı hattının işaret ettiği sağ orta-üst bölgeye tekneyi taşı."
            }
            s to msg
        }
        CompRule.NEGATIVE -> {
            val edgeDist = minOf(
                hypot(x - 0.22f, y - 0.72f),
                hypot(x - 0.78f, y - 0.72f)
            )
            val s = (100 - edgeDist * 175f).roundToInt().coerceIn(30, 100)
            val msg = if (s >= 85) {
                "Minimalist ustalık! Geniş boşluk tekneye güçlü bir yalnızlık ve nefes alanı verdi."
            } else {
                "Negatif alan yaratmak için özneyi karenin alt köşe taraflarına doğru çek."
            }
            s to msg
        }
    }
}
