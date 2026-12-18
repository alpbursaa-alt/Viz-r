package com.example.domain

/**
 * Rich Turkish photography taxonomy & scene inference helper for on-device ML labeling.
 */
object ExpertTurkishDictionary {
    private val labelTranslations = mapOf(
        // Nature & Landscapes
        "sky" to "Gökyüzü",
        "cloud" to "Bulut",
        "cumulus" to "Kümülüs Bulutu",
        "horizon" to "Ufuk",
        "water" to "Su",
        "sea" to "Deniz",
        "ocean" to "Okyanus",
        "lake" to "Göl",
        "river" to "Nehir",
        "waterfall" to "Şelale",
        "wave" to "Dalga",
        "beach" to "Sahil",
        "coast" to "Kıyı",
        "sand" to "Kum",
        "mountain" to "Dağ",
        "hill" to "Tepe",
        "valley" to "Vadi",
        "rock" to "Kaya",
        "cliff" to "Uçurum",
        "desert" to "Çöl",
        "snow" to "Kar",
        "ice" to "Buz",
        "fog" to "Sis",
        "mist" to "Pus",
        "rain" to "Yağmur",
        "sunset" to "Gün Batımı",
        "sunrise" to "Gün Doğumu",
        "dusk" to "Alacakaranlık",
        "dawn" to "Şafak",
        "twilight" to "Mavi Saat",
        "moon" to "Ay",
        "star" to "Yıldız",
        "forest" to "Orman",
        "woods" to "Koruluk",
        "tree" to "Ağaç",
        "branch" to "Dal",
        "leaf" to "Yaprak",
        "grass" to "Çimen",
        "meadow" to "Çayır",
        "field" to "Tarla/Alan",
        "plant" to "Bitki",
        "flower" to "Çiçek",
        "petal" to "Taç Yaprak",
        "blossom" to "Çiçeklenme",
        "garden" to "Bahçe",
        "park" to "Park",
        "nature" to "Doğa",
        "landscape" to "Manzara",
        "wilderness" to "Yaban Doğası",
        "reflection" to "Yansıma",
        "shadow" to "Gölge",
        "sunlight" to "Güneş Işığı",
        "ray" to "Işık Hüzmesi",

        // Urban & Architecture
        "building" to "Bina",
        "architecture" to "Mimari",
        "skyscraper" to "Gökdelen",
        "tower" to "Kule",
        "facade" to "Cephe",
        "window" to "Pencere",
        "door" to "Kapı",
        "arch" to "Kemer",
        "column" to "Sütun",
        "stairs" to "Merdiven",
        "balcony" to "Balkon",
        "roof" to "Çatı",
        "city" to "Şehir",
        "town" to "Kasaba",
        "urban" to "Kentsel",
        "street" to "Sokak",
        "alley" to "Ara Sokak",
        "road" to "Yol",
        "highway" to "Otoyol",
        "sidewalk" to "Kaldırım",
        "crosswalk" to "Yaya Geçidi",
        "bridge" to "Köprü",
        "tunnel" to "Tünel",
        "monument" to "Anıt",
        "statue" to "Heykel",
        "museum" to "Müze",
        "mosque" to "Cami",
        "church" to "Kilise",
        "castle" to "Kale",
        "ruin" to "Harabe",
        "night" to "Gece",
        "neon" to "Neon Işık",
        "lamp" to "Lamba",
        "streetlight" to "Sokak Lambası",
        "traffic" to "Trafik",
        "sign" to "Tabela",

        // People & Portrait
        "person" to "İnsan",
        "people" to "İnsanlar",
        "crowd" to "Kalabalık",
        "man" to "Erkek",
        "woman" to "Kadın",
        "child" to "Çocuk",
        "baby" to "Bebek",
        "portrait" to "Portre",
        "selfie" to "Özçekim",
        "face" to "Yüz",
        "smile" to "Gülümseme",
        "hair" to "Saç",
        "hand" to "El",
        "eye" to "Göz",
        "eyeglasses" to "Gözlük",
        "sunglasses" to "Güneş Gözlüğü",
        "hat" to "Şapka",
        "clothing" to "Kıyafet",
        "dress" to "Elbise",
        "jacket" to "Ceket",
        "fashion" to "Moda",
        "sport" to "Spor",
        "running" to "Koşu",
        "dance" to "Dans",
        "silhouette" to "Silüet",
        "couple" to "Çift",
        "wedding" to "Düğün",
        "concert" to "Konser",

        // Food & Product
        "food" to "Yemek",
        "dish" to "Tabak",
        "meal" to "Öğün",
        "dessert" to "Tatlı",
        "cake" to "Pasta",
        "bread" to "Ekmek",
        "fruit" to "Meyve",
        "vegetable" to "Sebze",
        "coffee" to "Kahve",
        "tea" to "Çay",
        "drink" to "İçecek",
        "cup" to "Fincan",
        "glass" to "Bardak",
        "bottle" to "Şişe",
        "tableware" to "Masa/Ürün",
        "plate" to "Tabak",
        "table" to "Masa",
        "restaurant" to "Restoran",
        "cafe" to "Kafe",
        "product" to "Ürün",
        "watch" to "Saat",
        "jewelry" to "Takı",
        "perfume" to "Parfüm",
        "shoe" to "Ayakkabı",
        "bag" to "Çanta",
        "book" to "Kitap",

        // Animals & Wildlife
        "animal" to "Hayvan",
        "pet" to "Evcil Hayvan",
        "cat" to "Kedi",
        "kitten" to "Yavru Kedi",
        "dog" to "Köpek",
        "puppy" to "Yavru Köpek",
        "bird" to "Kuş",
        "butterfly" to "Kelebek",
        "insect" to "Böcek",
        "horse" to "At",
        "fish" to "Balık",
        "wildlife" to "Yaban Hayatı",

        // Transport & Indoor
        "car" to "Araç",
        "automobile" to "Otomobil",
        "vehicle" to "Taşıt",
        "motorcycle" to "Motosiklet",
        "bicycle" to "Bisiklet",
        "bus" to "Otobüs",
        "train" to "Tren",
        "boat" to "Tekne",
        "ship" to "Gemi",
        "airplane" to "Uçak",
        "room" to "İç Mekân",
        "indoor" to "İç Mekân",
        "interior" to "İç Tasarım",
        "furniture" to "Mobilya",
        "chair" to "Sandalye",
        "sofa" to "Koltuk",
        "candle" to "Mum Işığı",
        "art" to "Sanat",
        "painting" to "Tablo",
        "music" to "Müzik",
        "guitar" to "Gitar",
        "camera" to "Kamera",

        // ML Kit Object Detection Coarse Categories
        "fashion good" to "Giyim / Aksesuar",
        "home good" to "Ev Eşyası",
        "place" to "Mekân / Yapı"
    )

    fun translateLabel(english: String): String {
        val key = english.trim().lowercase()
        return labelTranslations[key] ?: english.replaceFirstChar { it.uppercase() }
    }

    fun inferScene(
        rawLabels: List<Pair<String, Float>>,
        hasFaces: Boolean,
        hasPose: Boolean,
        faceAreaRatio: Float
    ): Pair<String, Int> {
        val lowerMap = rawLabels.associate { it.first.lowercase() to it.second }
        fun score(vararg keys: String): Float = keys.sumOf { (lowerMap[it] ?: 0f).toDouble() }.toFloat()

        val portraitScore = score("portrait", "person", "selfie", "face", "smile", "man", "woman", "child") +
            (if (hasFaces) 1.2f + (faceAreaRatio * 2.5f).coerceAtMost(0.8f) else 0f) +
            (if (hasPose) 0.5f else 0f)
        val nightScore = score("night", "neon", "dusk", "moon", "star", "streetlight", "concert", "candle")
        val foodScore = score("food", "dish", "meal", "dessert", "cake", "coffee", "tea", "drink", "tableware", "plate", "cup")
        val macroScore = score("flower", "petal", "blossom", "butterfly", "insect", "leaf") * 1.15f
        val archScore = score("building", "architecture", "skyscraper", "tower", "facade", "bridge", "monument", "mosque", "church", "stairs", "arch")
        val streetScore = score("street", "alley", "road", "city", "urban", "crosswalk", "traffic", "bicycle", "crowd")
        val landscapeScore = score("landscape", "mountain", "sea", "ocean", "lake", "river", "waterfall", "beach", "coast", "sunset", "sunrise", "forest", "sky", "valley", "horizon")
        val animalScore = score("animal", "pet", "cat", "dog", "bird", "horse", "wildlife", "kitten", "puppy")
        val vehicleScore = score("car", "automobile", "motorcycle", "train", "boat", "ship", "airplane")
        val indoorScore = score("room", "indoor", "interior", "furniture", "sofa", "chair")

        val candidates = listOf(
            "Portre" to portraitScore,
            "Gece & Düşük Işık" to nightScore,
            "Yemek / Ürün" to foodScore,
            "Makro / Doğa Detay" to macroScore,
            "Mimari" to archScore,
            "Sokak Fotoğrafçılığı" to streetScore,
            "Manzara" to landscapeScore,
            "Evcil / Yaban Hayatı" to animalScore,
            "Araç / Hareket" to vehicleScore,
            "İç Mekân" to indoorScore
        )
        val best = candidates.maxByOrNull { it.second } ?: return "Genel Çekim" to 55
        if (best.second < 0.45f) return "Genel Çekim" to 58
        val confidence = ((best.second / (best.second + 0.55f)) * 100f).toInt().coerceIn(55, 98)
        return best.first to confidence
    }
}
