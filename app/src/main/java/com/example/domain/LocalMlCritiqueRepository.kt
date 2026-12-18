package com.example.domain

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.label.ImageLabel
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs

sealed interface AiCritiqueResult {
    data class Success(
        val detectedLabels: List<String>,
        val sceneCategory: String,
        val summaryText: String
    ) : AiCritiqueResult

    data class Unavailable(val notice: String) : AiCritiqueResult
}

interface AiCritiqueRepository {
    val isCloudAvailable: Boolean
    val isLocalModelAvailable: Boolean
    suspend fun requestDetailedCritique(
        photoFile: File,
        exifSummary: String,
        localScoresSummary: String
    ): AiCritiqueResult
}

/**
 * 100% offline on-device ML critique engine powered by bundled Google ML Kit
 * Image Labeling (400+ categories) and Face Detection (framing, headroom,
 * rule-of-thirds eye placement, eyes-open & smile classification).
 * Zero internet connection required and zero bytes ever leave the device.
 */
class LocalMlCritiqueRepository : AiCritiqueRepository {
    override val isCloudAvailable: Boolean = false
    override val isLocalModelAvailable: Boolean = true

    private val imageLabeler by lazy {
        ImageLabeling.getClient(
            ImageLabelerOptions.Builder()
                .setConfidenceThreshold(0.55f)
                .build()
        )
    }

    private val faceDetector by lazy {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
                .build()
        )
    }

    override suspend fun requestDetailedCritique(
        photoFile: File,
        exifSummary: String,
        localScoresSummary: String
    ): AiCritiqueResult = withContext(Dispatchers.Default) {
        val bitmap = decodeScaled(photoFile, maxDimension = 960)
            ?: return@withContext AiCritiqueResult.Unavailable("Görsel okunamadı, lütfen başka bir fotoğraf dene.")

        try {
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            val labels: List<ImageLabel> = runCatching {
                imageLabeler.process(inputImage).awaitResult()
            }.getOrDefault(emptyList())

            val faces: List<Face> = runCatching {
                faceDetector.process(inputImage).awaitResult()
            }.getOrDefault(emptyList())

            val report = LocalMlCritiqueBuilder.buildTurkishCritique(
                rawLabels = labels.map { it.text to it.confidence },
                faces = faces.map { face ->
                    val box = face.boundingBox
                    FaceMetrics(
                        centerXNorm = box.centerX().toFloat() / bitmap.width.coerceAtLeast(1),
                        centerYNorm = box.centerY().toFloat() / bitmap.height.coerceAtLeast(1),
                        topNorm = box.top.toFloat() / bitmap.height.coerceAtLeast(1),
                        heightNorm = box.height().toFloat() / bitmap.height.coerceAtLeast(1),
                        headRollDeg = face.headEulerAngleZ,
                        leftEyeOpenProb = face.leftEyeOpenProbability,
                        rightEyeOpenProb = face.rightEyeOpenProbability,
                        smilingProb = face.smilingProbability
                    )
                },
                exifSummary = exifSummary,
                localScoresSummary = localScoresSummary
            )
            report
        } catch (e: Exception) {
            AiCritiqueResult.Unavailable("Yerel ML analizi sırasında hata oluştu: ${e.localizedMessage ?: "bilinmeyen hata"}")
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    private fun decodeScaled(file: File, maxDimension: Int): Bitmap? {
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxSide / sample > maxDimension) sample *= 2
        return BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exc ->
            if (cont.isActive) cont.resumeWithException(exc)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.cancel()
        }
    }
}

data class FaceMetrics(
    val centerXNorm: Float,
    val centerYNorm: Float,
    val topNorm: Float,
    val heightNorm: Float,
    val headRollDeg: Float = 0f,
    val leftEyeOpenProb: Float? = null,
    val rightEyeOpenProb: Float? = null,
    val smilingProb: Float? = null
)

/**
 * Pure Kotlin critique builder separated for deterministic Robolectric unit testing.
 */
object LocalMlCritiqueBuilder {
    private val labelTranslations = mapOf(
        "sky" to "Gökyüzü",
        "water" to "Su",
        "sea" to "Deniz",
        "ocean" to "Okyanus",
        "lake" to "Göl",
        "mountain" to "Dağ",
        "sunset" to "Gün Batımı",
        "sunrise" to "Gün Doğumu",
        "beach" to "Sahil",
        "forest" to "Orman",
        "tree" to "Ağaç",
        "plant" to "Bitki",
        "flower" to "Çiçek",
        "building" to "Bina",
        "architecture" to "Mimari",
        "city" to "Şehir",
        "street" to "Sokak",
        "road" to "Yol",
        "bridge" to "Köprü",
        "night" to "Gece",
        "food" to "Yemek",
        "coffee" to "Kahve",
        "tableware" to "Masa/Ürün",
        "person" to "İnsan",
        "smile" to "Gülümseme",
        "portrait" to "Portre",
        "cat" to "Kedi",
        "dog" to "Köpek",
        "animal" to "Hayvan",
        "car" to "Araç",
        "cloud" to "Bulut",
        "nature" to "Doğa",
        "landscape" to "Manzara",
        "room" to "İç Mekân",
        "indoor" to "İç Mekân"
    )

    fun translateLabel(english: String): String {
        val key = english.trim().lowercase()
        return labelTranslations[key] ?: english
    }

    fun inferSceneCategory(labelsLower: Set<String>, hasFaces: Boolean): String = when {
        hasFaces || "portrait" in labelsLower || "person" in labelsLower && "landscape" !in labelsLower -> "Portre"
        "night" in labelsLower -> "Gece Fotoğrafı"
        "food" in labelsLower || "coffee" in labelsLower || "tableware" in labelsLower -> "Yemek / Ürün"
        "flower" in labelsLower || "plant" in labelsLower && "forest" !in labelsLower -> "Makro / Doğa"
        "building" in labelsLower || "architecture" in labelsLower || "city" in labelsLower -> "Mimari / Sokak"
        "sea" in labelsLower || "sky" in labelsLower || "mountain" in labelsLower || "water" in labelsLower || "sunset" in labelsLower -> "Manzara"
        "cat" in labelsLower || "dog" in labelsLower || "animal" in labelsLower -> "Evcil / Yaban Hayatı"
        else -> "Genel Çekim"
    }

    fun buildTurkishCritique(
        rawLabels: List<Pair<String, Float>>,
        faces: List<FaceMetrics>,
        exifSummary: String,
        localScoresSummary: String
    ): AiCritiqueResult.Success {
        val lowerSet = rawLabels.map { it.first.lowercase() }.toSet()
        val translatedTop = rawLabels.take(5).map { (name, conf) ->
            "${translateLabel(name)} (%${(conf * 100).toInt()})"
        }
        val scene = inferSceneCategory(lowerSet, faces.isNotEmpty())

        val lines = mutableListOf<String>()
        lines.add("Algılanan Sahne: $scene (Yerel ML · Çevrimdışı)")
        if (translatedTop.isNotEmpty()) {
            lines.add("Öne çıkan öğeler: ${translatedTop.joinToString(", ")}")
        }

        // Face-specific photography framing & expression coaching
        if (faces.isNotEmpty()) {
            val f = faces.first()
            if (faces.size > 1) {
                lines.add("Karede ${faces.size} yüz tespit edildi; grup çekiminde f/4–f/5.6 kullanarak herkesi net tutabilirsin.")
            }
            val closedEyes = (f.leftEyeOpenProb != null && f.leftEyeOpenProb < 0.35f) ||
                (f.rightEyeOpenProb != null && f.rightEyeOpenProb < 0.35f)
            if (closedEyes) {
                lines.add("• Göz Uyarısı: Öznede gözler kısık/kapalı görünüyor; seri çekim (burst) modu kullanmayı dene.")
            }
            when {
                f.topNorm > 0.34f -> lines.add("• Baş Üstü Boşluğu (Headroom): Baş üstünde biraz fazla boşluk var; kamerayı hafif aşağı eğ.")
                f.topNorm < 0.04f -> lines.add("• Kırpma Uyarısı: Yüz üst kenara çok yakın; biraz geri adım atarak nefes alanı bırak.")
                else -> lines.add("• Baş Üstü Boşluğu: Portre için dengeli ve rahat.")
            }
            val nearCenter = abs(f.centerXNorm - 0.5f) < 0.09f
            if (nearCenter && faces.size == 1) {
                lines.add("• Kadraj Önerisi: Yüz tam merkezde; daha dinamik anlatım için 3×3 dikey çizgilerden birine kaydırabilirsin.")
            } else {
                lines.add("• Kadraj Önerisi: Yüz yerleşimi görsel dengeye uygun görünüyor.")
            }
            if (abs(f.headRollDeg) > 12f) {
                lines.add("• Baş Açısı: Belirgin baş eğimi (${"%.0f".format(f.headRollDeg)}°) var; dinamizm yoksa düz hizalama daha dingin görünür.")
            }
            if (f.smilingProb != null && f.smilingProb > 0.65f) {
                lines.add("• İfade: Doğal ve güçlü bir gülümseme yakalanmış!")
            }
        }

        // Scene-specific practical advice
        val sceneAdvice = when (scene) {
            "Manzara" -> "• Manzara İpucu: Ufku alt veya üst üçte bir çizgisine oturt ve ön planda bir kaya/kıyı gibi derinlik unsuru ara."
            "Portre" -> "• Portre İpucu: Yumuşak pencere veya altın saat ışığını yüze 45° yandan vererek (Rembrandt/Loop) derinlik oluştur."
            "Mimari / Sokak" -> "• Mimari İpucu: Dikey bina çizgilerinin eğilmemesi için telefonu yere dik tut ve öncü çizgilerden yararlan."
            "Gece Fotoğrafı" -> "• Gece İpucu: Titremeyi önlemek için telefonu sabit bir yüzeye daya; ışıklarda taşmayı önlemek için pozlamayı kıs."
            "Yemek / Ürün" -> "• Ürün İpucu: 45° yüksek açı veya kuş bakışı dene; sert flaş yerine yumuşak yan gün ışığı kullan."
            "Makro / Doğa" -> "• Makro İpucu: Çok yaklaşmak yerine hafif geri çekilip net odağı kilitle; rüzgârda yüksek enstantane seç."
            "Evcil / Yaban Hayatı" -> "• Hareket İpucu: Göz hizasına in ve hareketi dondurmak için enstantaneyi 1/500s civarında tut."
            else -> "• Genel İpucu: Ana konuyu belirginleştirip arka plandaki dağınıklığı azaltarak etkiyi güçlendirebilirsin."
        }
        lines.add(sceneAdvice)
        lines.add("Teknik Özet: $localScoresSummary")
        if (exifSummary.isNotBlank()) lines.add("EXIF: $exifSummary")

        return AiCritiqueResult.Success(
            detectedLabels = translatedTop,
            sceneCategory = scene,
            summaryText = lines.joinToString("\n")
        )
    }
}
