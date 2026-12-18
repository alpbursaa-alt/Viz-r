package com.example.sensors

import java.util.Calendar
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin

data class SolarRecommendation(
    val altitudeDeg: Float,
    val phaseTitle: String,
    val lightQuality: String,
    val advice: String,
    val colorTempKelvin: Int
)

/**
 * Offline solar altitude estimator using simplified astronomical declination & hour angle equations.
 */
object SolarHelper {
    fun estimateForHour(
        hourFloat: Float,
        latitudeDeg: Double = 41.01 // Default Istanbul latitude when location permission is declined
    ): SolarRecommendation {
        val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        val declinationRad = Math.toRadians(23.44 * sin(2.0 * PI * (dayOfYear - 81) / 365.0))
        val latRad = Math.toRadians(latitudeDeg.coerceIn(-66.0, 66.0))
        val hourAngleRad = Math.toRadians((hourFloat - 12.0) * 15.0)

        val sinAlt = (sin(latRad) * sin(declinationRad) +
            cos(latRad) * cos(declinationRad) * cos(hourAngleRad)).coerceIn(-1.0, 1.0)
        val altDeg = Math.toDegrees(asin(sinAlt)).toFloat()

        return when {
            altDeg < -6f -> SolarRecommendation(
                altitudeDeg = altDeg,
                phaseTitle = "Gece / Yıldız Saati",
                lightQuality = "Düşük yapay veya doğal ışık",
                advice = "Telefonu sabitle, uzun pozlama ve düşük ISO dene. Şehir ışıklarıyla kontrast yakala.",
                colorTempKelvin = 4200
            )
            altDeg in -6f..0f -> SolarRecommendation(
                altitudeDeg = altDeg,
                phaseTitle = "Mavi Saat",
                lightQuality = "Yumuşak lacivert alacakaranlık",
                advice = "Gökyüzü derin maviye dönerken sokak lambaları ısınır. Mimari ve kıyı çekimleri için büyülü bir an.",
                colorTempKelvin = 7800
            )
            altDeg in 0f..14f -> SolarRecommendation(
                altitudeDeg = altDeg,
                phaseTitle = "Altın Saat",
                lightQuality = "Sıcak, yumuşak ve uzun gölgeli",
                advice = "Portre, manzara ve yan ışık dokuları için en verimli zaman! Güneşe 45° açı vererek derinlik yarat.",
                colorTempKelvin = 3300
            )
            altDeg in 14f..35f -> SolarRecommendation(
                altitudeDeg = altDeg,
                phaseTitle = "Yumuşak Gün Işığı",
                lightQuality = "Dengeli doğal ışık",
                advice = "Sokak, seyahat ve mimari için harika kontrast. Parlak yüzlerde AE kilidiyle vurguları koru.",
                colorTempKelvin = 5200
            )
            else -> SolarRecommendation(
                altitudeDeg = altDeg,
                phaseTitle = "Sert Öğle Işığı",
                lightQuality = "Yüksek kontrast ve kısa sert gölgeler",
                advice = "Açık alanda göz altı gölgeleri sertleşir. Gölgeli bir alan bul veya siyah-beyaz geometrik kontrast çek.",
                colorTempKelvin = 5600
            )
        }
    }
}
