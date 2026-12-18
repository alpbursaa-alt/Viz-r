package com.example.sensors

import android.media.ExifInterface
import java.io.File

data class ExifExplanation(
    val technicalLine: String,
    val plainTurkishNotes: List<String>
)

/**
 * Reads JPEG EXIF metadata and translates camera settings into plain-language Turkish
 * explanations answering "why did this photo turn out this way?".
 */
object ExifExplainer {
    fun explainFile(file: File): ExifExplanation {
        val exif = runCatching { ExifInterface(file.absolutePath) }.getOrNull()
            ?: return ExifExplanation(
                technicalLine = "EXIF verisi okunamadı",
                plainTurkishNotes = listOf("Bu görselde gömülü kamera EXIF bilgisi bulunmuyor (simülasyon veya düzenlenmiş görsel olabilir).")
            )

        val fNumber = exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.toFloatOrNull()
        val exposureTime = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.toDoubleOrNull()
        @Suppress("DEPRECATION")
        val iso = exif.getAttribute(ExifInterface.TAG_ISO_SPEED_RATINGS)?.toIntOrNull()
        val focal = exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)?.let { parseRational(it) }
        val wb = exif.getAttributeInt(ExifInterface.TAG_WHITE_BALANCE, -1)
        val model = exif.getAttribute(ExifInterface.TAG_MODEL)

        return explainValues(fNumber, exposureTime, iso, focal, wb, model)
    }

    fun explainValues(
        fNumber: Float?,
        exposureTimeSec: Double?,
        iso: Int?,
        focalLengthMm: Float?,
        whiteBalanceMode: Int = -1,
        cameraModel: String? = null
    ): ExifExplanation {
        val parts = mutableListOf<String>()
        val notes = mutableListOf<String>()

        fNumber?.let {
            parts.add("f/${"%.1f".format(it)}")
            notes.add(
                when {
                    it <= 2.2f -> "f/${"%.1f".format(it)} geniş diyafram çok ışık aldı ve arka planı yumuşattı (sığ alan derinliği)."
                    it <= 5.6f -> "f/${"%.1f".format(it)} orta diyafram hem ışık hem genel netlik arasında dengeli bir sonuç verdi."
                    else -> "f/${"%.1f".format(it)} dar diyafram ön ve arka planı birlikte net tuttu."
                }
            )
        }

        exposureTimeSec?.let { t ->
            val label = if (t < 1.0 && t > 0.0) "1/${Math.round(1.0 / t)}s" else "${"%.1f".format(t)}s"
            parts.add(label)
            notes.add(
                when {
                    t <= 1.0 / 500.0 -> "$label hızlı enstantane hareketi net biçimde dondurdu."
                    t <= 1.0 / 60.0 -> "$label elde çekim için güvenli bir enstantane hızı sağladı."
                    else -> "$label yavaş enstantane daha fazla ışık aldı; hareket varsa bulanıklık oluşmuş olabilir."
                }
            )
        }

        iso?.let {
            parts.add("ISO $it")
            notes.add(
                when {
                    it <= 200 -> "ISO $it sayesinde görüntü temiz ve kumlanmasız kaldı."
                    it <= 800 -> "ISO $it dengeli ışık hassasiyetiyle düşük gürültü üretti."
                    else -> "ISO $it loş ışıkta çekimi aydınlattı ancak gölgelerde hafif kumlanma artabilir."
                }
            )
        }

        focalLengthMm?.let {
            parts.add("${"%.0f".format(it)}mm")
        }

        if (whiteBalanceMode == 1) { // EXIF WhiteBalance value 1 = Manual
            notes.add("Manuel beyaz dengesi kullanıldı; renk sıcaklığını çekim ortamına göre kendin belirledin.")
        }

        if (notes.isEmpty()) {
            notes.add("Standart otomatik çekim verileri kullanıldı veya görsel EXIF başlığı içermiyor.")
        }

        val header = buildString {
            if (!cameraModel.isNullOrBlank()) append("$cameraModel · ")
            if (parts.isNotEmpty()) append(parts.joinToString(" · "))
            else append("EXIF verisi sınırlı")
        }

        return ExifExplanation(technicalLine = header, plainTurkishNotes = notes)
    }

    private fun parseRational(raw: String): Float? {
        return if ("/" in raw) {
            val (n, d) = raw.split("/").mapNotNull { it.toFloatOrNull() }
                .takeIf { it.size == 2 && it[1] != 0f } ?: return null
            n / d
        } else {
            raw.toFloatOrNull()
        }
    }
}
