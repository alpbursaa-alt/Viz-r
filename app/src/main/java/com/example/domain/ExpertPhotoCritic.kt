package com.example.domain

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

data class FaceMetrics(
    val centerXNorm: Float,
    val centerYNorm: Float,
    val leftNorm: Float = (centerXNorm - 0.1f).coerceIn(0f, 1f),
    val topNorm: Float,
    val heightNorm: Float,
    val rightNorm: Float = (centerXNorm + 0.1f).coerceIn(0f, 1f),
    val bottomNorm: Float = (topNorm + heightNorm).coerceIn(0f, 1f),
    val headRollDeg: Float = 0f,
    val headYawDeg: Float = 0f,
    val leftEyeOpenProb: Float? = null,
    val rightEyeOpenProb: Float? = null,
    val smilingProb: Float? = null,
    val leftEyePos: DetectedPoint? = null,
    val rightEyePos: DetectedPoint? = null
) {
    val area: Float get() = (rightNorm - leftNorm).coerceAtLeast(0f) * (bottomNorm - topNorm).coerceAtLeast(0f)
    fun toNormRect() = NormRect(leftNorm, topNorm, rightNorm, bottomNorm)
}

data class DetectedObjectMetrics(
    val rect: NormRect,
    val label: String,
    val confidence: Float
)

data class PoseMetrics(
    val skeletonLines: List<PoseSkeletonLine>,
    val jointsNearBottomEdge: List<String>,
    val jointsNearSideEdge: List<String>,
    val shoulderTiltDeg: Float,
    val noseXNorm: Float?
)

/**
 * Expert photography fusion critic combining 4 bundled ML Kit models
 * (Labeling, Face+Landmarks, Object Detection, Pose) with pixel-level CV signals
 * and EXIF context into a prioritized, actionable Turkish critique report.
 */
object ExpertPhotoCritic {

    private val powerPoints = listOf(
        1f / 3f to 1f / 3f,
        2f / 3f to 1f / 3f,
        1f / 3f to 2f / 3f,
        2f / 3f to 2f / 3f
    )

    fun evaluate(
        rawLabels: List<Pair<String, Float>>,
        faces: List<FaceMetrics>,
        objects: List<DetectedObjectMetrics>,
        pose: PoseMetrics?,
        signals: VisionSignals,
        exifSummary: String,
        modelsExecutedCount: Int,
        durationMs: Long
    ): ExpertCritiqueReport {
        val topLabels = rawLabels
            .sortedByDescending { it.second }
            .take(6)
            .map { (name, conf) ->
                LabeledItem(
                    nameTr = ExpertTurkishDictionary.translateLabel(name),
                    confidencePct = (conf * 100f).roundToInt().coerceIn(1, 100)
                )
            }

        val primaryFace = faces.maxByOrNull { it.area }
        val primaryObject = objects.maxByOrNull { it.rect.area }
        val (scene, sceneConf) = ExpertTurkishDictionary.inferScene(
            rawLabels = rawLabels,
            hasFaces = faces.isNotEmpty(),
            hasPose = pose != null,
            faceAreaRatio = primaryFace?.area ?: 0f
        )

        val strengths = mutableListOf<String>()
        val fixes = mutableListOf<PrioritizedFix>()
        val overlayBoxes = mutableListOf<DetectedOverlayBox>()
        val eyePoints = mutableListOf<DetectedPoint>()

        // Build visual overlay boxes
        faces.forEachIndexed { idx, f ->
            overlayBoxes.add(
                DetectedOverlayBox(
                    left = f.leftNorm,
                    top = f.topNorm,
                    right = f.rightNorm,
                    bottom = f.bottomNorm,
                    label = if (idx == 0) "Ana Yüz" else "Yüz ${idx + 1}",
                    kind = OverlayKind.FACE
                )
            )
            f.leftEyePos?.let { eyePoints.add(it) }
            f.rightEyePos?.let { eyePoints.add(it) }
        }
        objects.forEachIndexed { idx, obj ->
            val touchesEdge = obj.rect.left < 0.02f || obj.rect.right > 0.98f ||
                obj.rect.top < 0.02f || obj.rect.bottom > 0.98f
            val isPrimary = idx == 0 && faces.isEmpty()
            overlayBoxes.add(
                DetectedOverlayBox(
                    left = obj.rect.left,
                    top = obj.rect.top,
                    right = obj.rect.right,
                    bottom = obj.rect.bottom,
                    label = obj.label,
                    kind = when {
                        isPrimary -> OverlayKind.PRIMARY_SUBJECT
                        touchesEdge && obj.rect.area < 0.14f -> OverlayKind.EDGE_WARNING
                        else -> OverlayKind.SECONDARY_OBJECT
                    }
                )
            )
        }

        // --- 1. Composition & Rule of Thirds ---
        var compScore = 80
        val anchorPoint = when {
            primaryFace?.leftEyePos != null && primaryFace.rightEyePos != null -> {
                ((primaryFace.leftEyePos.x + primaryFace.rightEyePos.x) * 0.5f) to
                    ((primaryFace.leftEyePos.y + primaryFace.rightEyePos.y) * 0.5f)
            }
            primaryFace != null -> primaryFace.centerXNorm to (primaryFace.topNorm + primaryFace.heightNorm * 0.35f)
            primaryObject != null -> primaryObject.rect.centerX to primaryObject.rect.centerY
            else -> signals.saliencyCenterX to signals.saliencyCenterY
        }

        val minDistToThirds = powerPoints.minOf { (px, py) ->
            hypot(anchorPoint.first - px, anchorPoint.second - py)
        }
        when {
            minDistToThirds <= 0.10f -> {
                compScore += 14
                strengths.add("Ana özne üçler kuralının güçlü kesişim noktalarından birinde çok dengeli konumlanmış.")
            }
            minDistToThirds <= 0.17f -> {
                compScore += 6
            }
            abs(anchorPoint.first - 0.5f) < 0.08f && faces.size <= 1 && scene != "Mimari" -> {
                compScore -= 8
                fixes.add(
                    PrioritizedFix(
                        priority = FixPriority.MEDIUM,
                        title = "Merkezden Kaçın (3×3 Yerleşim)",
                        detail = "Ana özne kadrajın tam ortasında duruyor; bu durum çoğu sahnede durağan bir etki yaratır.",
                        actionTip = "Kamerayı hafifçe kaydırıp özneyi sol veya sağ dikey 1/3 çizgisine yerleştir."
                    )
                )
            }
        }

        // Object frame fill & edge clutter checks
        if (primaryObject != null && primaryFace == null) {
            val fill = primaryObject.rect.area
            when {
                fill < 0.05f -> {
                    compScore -= 12
                    fixes.add(
                        PrioritizedFix(
                            priority = FixPriority.HIGH,
                            title = "Özne Kadrajda Çok Küçük",
                            detail = "Ana konu karenin yalnızca %${(fill * 100).roundToInt()}'ini kaplıyor.",
                            actionTip = "İki adım yaklaş veya 2×/3× tele lensle çerçeveyi güçlendir."
                        )
                    )
                }
                fill > 0.78f -> {
                    compScore -= 8
                    fixes.add(
                        PrioritizedFix(
                            priority = FixPriority.MEDIUM,
                            title = "Sıkışık Kadraj (Nefes Payı Eksik)",
                            detail = "Ana konu kenarlara çok yaklaşmış durumda.",
                            actionTip = "Biraz geri çekilerek çevresinde nefes alanı bırak."
                        )
                    )
                }
                fill in 0.18f..0.62f -> {
                    compScore += 4
                    strengths.add("Özne–boşluk oranı (%${(fill * 100).roundToInt()}) izleyici odaklanması için ideal.")
                }
            }
        }

        val edgeDistractions = objects.count {
            it != primaryObject && it.rect.area < 0.14f &&
                (it.rect.left < 0.025f || it.rect.right > 0.975f || it.rect.top < 0.025f || it.rect.bottom > 0.975f)
        }
        if (edgeDistractions > 0) {
            compScore -= (edgeDistractions * 5).coerceAtMost(12)
            fixes.add(
                PrioritizedFix(
                    priority = FixPriority.POLISH,
                    title = "Kenar Dağınıklığı",
                    detail = "Kadraj kenarında yarım kesilmiş $edgeDistractions dikkat dağıtıcı nesne algılandı.",
                    actionTip = "Açıyı hafifçe daralt veya bu nesneleri kırpma alanının dışına al."
                )
            )
        }
        if (signals.brightBorderDistraction) {
            compScore -= 6
            fixes.add(
                PrioritizedFix(
                    priority = FixPriority.POLISH,
                    title = "Parlak Kenar Dikkat Çekiyor",
                    detail = "Çerçeve sınırındaki yüksek parlaklık gözü ana konudan dışarı çekiyor.",
                    actionTip = "Kenarı hafifçe kırpmak veya vinyet uygulamak odağı merkeze taşır."
                )
            )
        }
        val compDiag = when {
            compScore >= 88 -> "Güçlü 3×3 denge ve temiz kenarlar"
            compScore >= 72 -> "İyi yerleşim, küçük iyileştirme mümkün"
            else -> "Özne konumu ve boşluk yeniden dengelenmeli"
        }

        // --- 2. Focus, Sharpness & Subject/Background Separation (Bokeh vs Back-Focus) ---
        val globalSharpScore = ((signals.overallSharpnessVar / 850.0) * 100.0).roundToInt().coerceIn(24, 98)
        var focusScore = globalSharpScore
        var depthSummary = "Genel netlik odaklı (tek düzlem)"

        val sVar = signals.subjectSharpnessVar
        val bVar = signals.backgroundSharpnessVar
        if (sVar != null && bVar != null && bVar > 10.0) {
            val ratio = sVar / bVar
            when {
                ratio >= 1.55 && sVar >= 180.0 -> {
                    focusScore = (focusScore + 12).coerceIn(30, 99)
                    depthSummary = "Güçlü alan derinliği (özne net, arka plan yumuşak · bokeh)"
                    strengths.add("Özne arka plandan çok başarılı ayrılmış; alan derinliği etkisi profesyonel görünüyor.")
                }
                ratio <= 0.62 && bVar >= 260.0 -> {
                    focusScore = (focusScore - 18).coerceIn(20, 85)
                    depthSummary = "Odak arka plana kaçmış olabilir (back-focus)"
                    fixes.add(
                        PrioritizedFix(
                            priority = FixPriority.HIGH,
                            title = "Odak Kaçırma (Back-Focus) Uyarısı",
                            detail = "Arka plan özneden daha keskin ölçüldü.",
                            actionTip = "Çekimden önce doğrudan öznenin gözüne/merkezine dokunarak odağı kilitle."
                        )
                    )
                }
                else -> {
                    depthSummary = "Dengeli netlik (özne ve arka plan benzer keskinlikte)"
                }
            }
        }
        if (globalSharpScore < 56) {
            fixes.add(
                PrioritizedFix(
                    priority = FixPriority.HIGH,
                    title = "Hareket veya Odak Bulanıklığı",
                    detail = "Görüntü genelinde kenar keskinliği düşük.",
                    actionTip = "Dirseklerini gövdenle destekle ve enstantaneyi en az 1/250s değerine yükselt."
                )
            )
        }
        val focusDiag = if (focusScore >= 82) "Keskin odak ve net özne ayrımı" else depthSummary

        // --- 3. Exposure & Dynamic Range ---
        val lumPenalty = abs(signals.meanLum - 128f) * 0.42f
        val clipPenalty = (signals.overexposedFrac + signals.underexposedFrac) * 165f
        val expScore = (100f - lumPenalty - clipPenalty).roundToInt().coerceIn(22, 98)
        if (signals.overexposedFrac > 0.10f) {
            fixes.add(
                PrioritizedFix(
                    priority = FixPriority.HIGH,
                    title = "Parlak Alan Taşması (Patlama)",
                    detail = "Karenin %${(signals.overexposedFrac * 100).roundToInt()}'i tamamen beyaza ulaşmış; doku kaybolmuş.",
                    actionTip = "Pozlama telafisini -0.7 ile -1.3 EV arasına çek veya gökyüzüne dokunarak ölçüm yap."
                )
            )
        }
        if (signals.underexposedFrac > 0.18f && scene != "Gece & Düşük Işık") {
            fixes.add(
                PrioritizedFix(
                    priority = FixPriority.HIGH,
                    title = "Karanlık Gölge Alanlar",
                    detail = "Karenin %${(signals.underexposedFrac * 100).roundToInt()}'i detayların kaybolduğu derin gölgede.",
                    actionTip = "Işık kaynağına dön veya enstantaneyi düşürerek / ISO'yu bir kademe artırarak telafi et."
                )
            )
        }
        if (primaryFace != null && signals.subjectMeanLum != null) {
            val bgDelta = signals.meanLum - signals.subjectMeanLum
            if (bgDelta > 45f) {
                fixes.add(
                    PrioritizedFix(
                        priority = FixPriority.HIGH,
                        title = "Ters Işıkta Karanlık Yüz",
                        detail = "Arka plan yüzden belirgin biçimde daha parlak; yüz detayları gölgede kalmış.",
                        actionTip = "Yüzün üzerine dokunarak pozlama ölçümü al veya reflektör/yumuşak dolgu kullan."
                    )
                )
            }
        }
        val expDiag = when {
            expScore >= 85 -> "Dengeli histogram, temiz açık ve koyu tonlar"
            signals.overexposedFrac > 0.1f -> "Parlak bölgelerde detay kaybı var"
            signals.underexposedFrac > 0.18f -> "Gölge bölgeler fazla karanlık"
            else -> "Küçük bir pozlama ince ayarıyla parlar"
        }

        // --- 4. Light Direction & Quality ---
        var lightScore = (92f - abs(signals.stdLum - 56f) * 0.72f).roundToInt().coerceIn(32, 97)
        var lightSummary = "${signals.lightDirectionLabel} · ${signals.lightQualityLabel}"
        if (primaryFace != null && signals.faceLightingRatio != null) {
            val fr = signals.faceLightingRatio
            val faceLightNote = when {
                fr >= 2.2f -> "Dramatik Rembrandt / Split ışık"
                fr >= 1.38f -> {
                    lightScore = (lightScore + 6).coerceAtMost(98)
                    strengths.add("Yüzde doğal yan ışık oranı (${"%.1f".format(fr)}:1) güçlü boyut hissi oluşturmuş.")
                    "Boyutlu Yan (Loop) ışık"
                }
                else -> "Yumuşak Ön (Düz) ışık"
            }
            lightSummary = "$faceLightNote · ${signals.lightQualityLabel}"
        }
        if (signals.stdLum < 30f) {
            fixes.add(
                PrioritizedFix(
                    priority = FixPriority.MEDIUM,
                    title = "Düz ve Kontrastsız Işık",
                    detail = "Aydınlık ve gölge ayrımı zayıf olduğu için görüntü düz görünüyor.",
                    actionTip = "Altın saatte veya pencereden 45° yan ışık alarak derinlik oluştur."
                )
            )
        } else if (signals.lightDirectionLabel.startsWith("Sert Tepe")) {
            fixes.add(
                PrioritizedFix(
                    priority = FixPriority.MEDIUM,
                    title = "Sert Tepe Işığı (Öğlen Güneşi)",
                    detail = "Yüksek kontrast sert gölgeler oluşturuyor.",
                    actionTip = "Mümkünse gölgeye geçip yansıyan yumuşak ışık kullan ya da gün batımını bekle."
                )
            )
        }
        val lightDiag = lightSummary

        // --- 5. Color Harmony & White Balance ---
        var colorScore = signals.colorHarmonyScore
        if (signals.saturationOvershoot) {
            colorScore -= 12
            fixes.add(
                PrioritizedFix(
                    priority = FixPriority.POLISH,
                    title = "Aşırı Doygunluk Riski",
                    detail = "Belirli renk kanalları aşırı doymuş görünüyor; doğal geçişler sertleşebilir.",
                    actionTip = "Düzenlemede doygunluğu -10% kısarak daha sinematik tonlar elde et."
                )
            )
        }
        if (signals.whiteBalanceNote.contains("sapma")) {
            colorScore -= 10
            fixes.add(
                PrioritizedFix(
                    priority = FixPriority.MEDIUM,
                    title = "Beyaz Dengesi Sapması",
                    detail = signals.whiteBalanceNote,
                    actionTip = "PRO modda beyaz dengesini (Kelvin) sahneye göre nötrle."
                )
            )
        } else if (signals.colorHarmonyScore >= 88) {
            strengths.add("Renk uyumu oldukça güçlü: ${signals.colorHarmonyLabel}.")
        }
        colorScore = colorScore.coerceIn(35, 98)
        val colorDiag = "${signals.colorHarmonyLabel} · ${signals.whiteBalanceNote}"

        // --- 6. Sensor Noise / ISO Cleanliness ---
        val noiseScore = when {
            signals.noiseEstimate < 3.0f -> 95
            signals.noiseEstimate < 5.5f -> 82
            signals.noiseEstimate < 8.5f -> 65
            else -> 44
        }
        val noiseSummary = when {
            noiseScore >= 90 -> "Çok temiz · düşük ISO gürültüsü"
            noiseScore >= 75 -> "Kabul edilebilir hafif doku"
            noiseScore >= 60 -> "Orta düzey kumlanma (ISO kaynaklı)"
            else -> "Belirgin dijital gürültü (yüksek ISO)"
        }
        if (noiseScore < 68) {
            fixes.add(
                PrioritizedFix(
                    priority = FixPriority.MEDIUM,
                    title = "Yüksek Kumlanma / ISO Gürültüsü",
                    detail = "Düz alanlarda dijital karıncalanma tespit edildi.",
                    actionTip = "ISO değerini düşür, telefonu sabitle veya ışığı biraz artır."
                )
            )
        }

        // --- 7. Horizon & Geometry ---
        val tiltAbs = abs(signals.horizonTiltDeg)
        var geomScore = (96f - tiltAbs * 5.2f).roundToInt().coerceIn(24, 98)
        if (tiltAbs > 2.0f) {
            val dir = if (signals.horizonTiltDeg > 0f) "sağa" else "sola"
            fixes.add(
                PrioritizedFix(
                    priority = FixPriority.HIGH,
                    title = "Ufuk Çizgisi Eğik (${"%.1f".format(tiltAbs)}° $dir)",
                    detail = "Eğik ufuk izleyicide dengesizlik hissi uyandırır.",
                    actionTip = "Üstteki 'Ufku Otomatik Düzelt' butonuyla tek dokunuşta hizala."
                )
            )
        } else {
            strengths.add("Ufuk ve yatay eksen son derece dengeli (${"%.1f".format(tiltAbs)}°).")
        }
        val hY = signals.detectedHorizonNormY
        if (hY != null && (scene == "Manzara" || scene == "Sokak Fotoğrafçılığı") && hY in 0.43f..0.57f) {
            geomScore = (geomScore - 10).coerceAtLeast(30)
            fixes.add(
                PrioritizedFix(
                    priority = FixPriority.POLISH,
                    title = "Ufuk Çizgisi Tam Ortada",
                    detail = "Ufuk kareyi iki eşit parçaya bölerek derinliği azaltıyor.",
                    actionTip = "Gökyüzü etkileyiciyse ufku alt 1/3'e, ön plan güçlüyse üst 1/3'e yerleştir."
                )
            )
        }
        val geomDiag = if (tiltAbs <= 1.2f) "Temiz hizalanmış ufuk (${"%.1f".format(tiltAbs)}°)" else "Eğim: ${"%.1f".format(tiltAbs)}°"

        // --- 8. Portrait & Full-Body Pose Evaluation ---
        val subScores = mutableListOf(
            ExpertCriterionScore("Kompozisyon & 3×3", compScore.coerceIn(25, 99), compDiag),
            ExpertCriterionScore("Odak & Alan Derinliği", focusScore.coerceIn(25, 99), focusDiag),
            ExpertCriterionScore("Pozlama & Dinamik Aralık", expScore, expDiag),
            ExpertCriterionScore("Işık Kalitesi & Yönü", lightScore, lightDiag),
            ExpertCriterionScore("Renk Uyumu & WB", colorScore, colorDiag),
            ExpertCriterionScore("Gürültü / ISO Temizliği", noiseScore, noiseSummary),
            ExpertCriterionScore("Ufuk & Geometri", geomScore, geomDiag)
        )

        if (primaryFace != null || pose != null) {
            var portraitScore = 88
            val portraitNotes = mutableListOf<String>()

            if (primaryFace != null) {
                if (faces.size > 1) {
                    portraitNotes.add("${faces.size} kişilik grup")
                    fixes.add(
                        PrioritizedFix(
                            priority = FixPriority.POLISH,
                            title = "Grup Netlik Derinliği",
                            detail = "Karede ${faces.size} yüz tespit edildi.",
                            actionTip = "Tüm yüzlerin net olması için f/4–f/5.6 diyafram aralığını tercih et."
                        )
                    )
                }

                // Blink / eyes closed warning
                val closedEyes = (primaryFace.leftEyeOpenProb != null && primaryFace.leftEyeOpenProb < 0.35f) ||
                    (primaryFace.rightEyeOpenProb != null && primaryFace.rightEyeOpenProb < 0.35f)
                if (closedEyes) {
                    portraitScore -= 18
                    fixes.add(
                        PrioritizedFix(
                            priority = FixPriority.HIGH,
                            title = "Gözler Kapalı / Kısık",
                            detail = "Ana yüzün göz açıklığı düşük algılandı.",
                            actionTip = "Portrelerde seri çekim (burst) kullanarak en doğal anı yakala."
                        )
                    )
                }

                // Headroom
                when {
                    primaryFace.topNorm > 0.34f -> {
                        portraitScore -= 10
                        fixes.add(
                            PrioritizedFix(
                                priority = FixPriority.MEDIUM,
                                title = "Fazla Baş Üstü Boşluğu (Headroom)",
                                detail = "Başın üstünde gereğinden fazla boş alan bırakılmış.",
                                actionTip = "Kamerayı hafifçe aşağı eğip göz çizgisini üst 1/3 çizgisine taşı."
                            )
                        )
                    }
                    primaryFace.topNorm < 0.045f -> {
                        portraitScore -= 12
                        fixes.add(
                            PrioritizedFix(
                                priority = FixPriority.MEDIUM,
                                title = "Baş Kenara Çok Yakın",
                                detail = "Kırpılma riski var; üstte nefes alanı yetersiz.",
                                actionTip = "Bir adım geri atarak başın üzerinde %8–15 boşluk bırak."
                            )
                        )
                    }
                    else -> {
                        strengths.add("Portre baş üstü boşluğu (headroom) dengeli ve rahat.")
                    }
                }

                // Lead room / gaze direction rule
                if (abs(primaryFace.headYawDeg) > 16f) {
                    val lookingRight = primaryFace.headYawDeg < 0f
                    val spaceAhead = if (lookingRight) 1f - primaryFace.rightNorm else primaryFace.leftNorm
                    if (spaceAhead < 0.22f) {
                        portraitScore -= 10
                        fixes.add(
                            PrioritizedFix(
                                priority = FixPriority.MEDIUM,
                                title = "Bakış Yönünde Boşluk (Lead Room) Eksik",
                                detail = "Özne ${if (lookingRight) "sağa" else "sola"} bakıyor ama o tarafta yeterli boşluk yok.",
                                actionTip = "Kamerayı öznenin baktığı yöne kaydırarak nefes alanı aç."
                            )
                        )
                    } else {
                        strengths.add("Bakış yönünde bırakılan boşluk (lead room) anlatımı güçlendirmiş.")
                    }
                }

                if (primaryFace.smilingProb != null && primaryFace.smilingProb > 0.65f) {
                    portraitScore = (portraitScore + 6).coerceAtMost(99)
                    portraitNotes.add("doğal gülümseme")
                    strengths.add("Güçlü ve samimi bir yüz ifadesi yakalanmış!")
                }
                if (abs(primaryFace.headRollDeg) > 14f) {
                    portraitNotes.add("eğik baş (${"%.0f".format(primaryFace.headRollDeg)}°)")
                }
            }

            // Full-body Pose crop & posture check
            if (pose != null) {
                if (pose.jointsNearBottomEdge.isNotEmpty()) {
                    portraitScore -= 14
                    val jointNames = pose.jointsNearBottomEdge.distinct().joinToString(", ")
                    fixes.add(
                        PrioritizedFix(
                            priority = FixPriority.HIGH,
                            title = "Eklem Hizasından Kırpma Uyarısı",
                            detail = "Kare $jointNames hizasında bitiyor; klasik portre kuralına göre eklemlerden kesmek akışı bozar.",
                            actionTip = "Bunun yerine diz üstü (mid-thigh), bel üstü veya tam boy kadraj seç."
                        )
                    )
                }
                if (pose.jointsNearSideEdge.isNotEmpty()) {
                    portraitScore -= 6
                    portraitNotes.add("yan kenar kesintisi")
                }
                if (abs(pose.shoulderTiltDeg) in 5f..18f) {
                    portraitScore = (portraitScore + 5).coerceAtMost(99)
                    strengths.add("Hafif omuz açısı (${"%.0f".format(pose.shoulderTiltDeg)}°) poza dinamizm katmış.")
                }
            }

            val portraitDiag = if (portraitNotes.isEmpty()) "Dengeli yüz/poz yerleşimi" else portraitNotes.joinToString(" · ")
            subScores.add(ExpertCriterionScore("Portre & Beden Kadrajı", portraitScore.coerceIn(25, 99), portraitDiag))
        }

        // Weighted overall expert score
        val overallScore = computeWeightedOverall(subScores)
        val grade = when {
            overallScore >= 90 -> "Başyapıt Adayı"
            overallScore >= 80 -> "Usta İşi"
            overallScore >= 70 -> "Çok İyi"
            overallScore >= 58 -> "Gelişime Açık"
            else -> "Yeniden Çekilebilir"
        }

        val sortedFixes = fixes.sortedBy { it.priority.sortOrder }.take(5)
        val settingsAdvice = buildCameraSettingsAdvice(scene, signals, exifSummary, faces.size)

        val plainSummary = buildString {
            appendLine("$grade ($overallScore/100) · Sahne: $scene (%$sceneConf)")
            appendLine("Işık: $lightSummary")
            appendLine("Renk Uyumu: ${signals.colorHarmonyLabel}")
            appendLine("Alan Derinliği: $depthSummary")
            if (strengths.isNotEmpty()) {
                appendLine("Güçlü Yönler: ${strengths.take(2).joinToString(" ")}")
            }
            if (sortedFixes.isNotEmpty()) {
                appendLine("Öncelikli Öneri: ${sortedFixes.first().title} — ${sortedFixes.first().actionTip}")
            }
            append("Önerilen Ayar: $settingsAdvice")
        }

        return ExpertCritiqueReport(
            overallScore = overallScore,
            gradeTitle = grade,
            sceneCategory = scene,
            sceneConfidencePct = sceneConf,
            topLabels = topLabels,
            subScores = subScores,
            lightAnalysis = lightSummary,
            colorHarmony = signals.colorHarmonyLabel,
            noiseSummary = noiseSummary,
            depthSeparationSummary = depthSummary,
            strengths = strengths.ifEmpty { listOf("Fotoğraf analiz edildi; iyileştirme adımlarıyla skoru hızla yükseltebilirsin.") },
            prioritizedFixes = sortedFixes,
            cameraSettingsAdvice = settingsAdvice,
            detectedBoxes = overlayBoxes,
            eyePoints = eyePoints,
            poseLines = pose?.skeletonLines.orEmpty(),
            detectedHorizonNormY = signals.detectedHorizonNormY,
            modelsExecutedCount = modelsExecutedCount,
            analysisDurationMs = durationMs,
            plainTextSummary = plainSummary
        )
    }

    private fun computeWeightedOverall(subScores: List<ExpertCriterionScore>): Int {
        if (subScores.isEmpty()) return 70
        val map = subScores.associateBy { it.name }
        val base =
            (map["Kompozisyon & 3×3"]?.score ?: 75) * 0.22f +
                (map["Odak & Alan Derinliği"]?.score ?: 75) * 0.18f +
                (map["Pozlama & Dinamik Aralık"]?.score ?: 75) * 0.18f +
                (map["Işık Kalitesi & Yönü"]?.score ?: 75) * 0.14f +
                (map["Renk Uyumu & WB"]?.score ?: 75) * 0.10f +
                (map["Gürültü / ISO Temizliği"]?.score ?: 75) * 0.08f +
                (map["Ufuk & Geometri"]?.score ?: 75) * 0.10f
        val portrait = map["Portre & Beden Kadrajı"]?.score
        val finalScore = if (portrait != null) base * 0.80f + portrait * 0.20f else base
        return finalScore.roundToInt().coerceIn(0, 100)
    }

    private fun buildCameraSettingsAdvice(
        scene: String,
        signals: VisionSignals,
        exifSummary: String,
        faceCount: Int
    ): String {
        val base = when (scene) {
            "Portre" -> if (faceCount > 1) "f/4–f/5.6 · 1/250s · ISO 100–200" else "f/1.8–f/2.8 · 1/250s · ISO 100"
            "Manzara" -> "f/8–f/11 · 1/125s · ISO 100 (tripod ile 1/15s–2s)"
            "Gece & Düşük Işık" -> "f/1.8 · 1/30s (sabit tut) · ISO 800–1600"
            "Mimari" -> "f/8 · 1/250s · ISO 100 · Geniş açı & dik hiza"
            "Sokak Fotoğrafçılığı" -> "f/5.6 · 1/500s · Otomatik ISO (max 1600)"
            "Yemek / Ürün" -> "f/2.8–f/4 · 1/125s · ISO 100–200 · 45° yan ışık"
            "Makro / Doğa Detay" -> "f/5.6–f/8 · 1/500s · ISO 200"
            "Evcil / Yaban Hayatı" -> "f/2.8–f/4 · 1/1000s · Otomatik ISO"
            "Araç / Hareket" -> "f/4 · 1/1000s (dondur) veya 1/60s (panning)"
            else -> "f/4 · 1/250s · ISO 100–400"
        }
        val evHint = when {
            signals.overexposedFrac > 0.1f -> " · EV -0.7"
            signals.underexposedFrac > 0.2f -> " · EV +0.7"
            else -> ""
        }
        val exifSuffix = if (exifSummary.isNotBlank() && !exifSummary.contains("Standart")) " (mevcut: $exifSummary)" else ""
        return "$base$evHint$exifSuffix"
    }
}
