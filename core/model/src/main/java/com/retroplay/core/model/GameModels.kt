package com.retroplay.core.model

enum class GameTechType(val displayNameAr: String, val displayNameEn: String) {
    HTML5("HTML5 / WebGL", "HTML5 / WebGL"),
    FLASH_SWF("Adobe Flash (Ruffle)", "Adobe Flash (Ruffle)"),
    ADOBE_AIR("Adobe AIR (تطبيق مستقل)", "Adobe AIR (Standalone)"),
    UNKNOWN("تصفح قياسي (غير محدد)", "Standard Web (Unknown)")
}

enum class DetectionConfidence(val labelAr: String, val score: Int) {
    HIGH("ثقة عالية", 90),
    MEDIUM("ثقة متوسطة", 60),
    LOW("ثقة منخفضة", 30)
}

data class DetectionResult(
    val techType: GameTechType,
    val confidence: DetectionConfidence,
    val reason: String,
    val detectedResourceUrls: List<String> = emptyList()
)

data class DomInspectionSignals(
    val pageUrl: String,
    val hasCanvas: Boolean = false,
    val hasWebGl: Boolean = false,
    val hasAudioContext: Boolean = false,
    val swfEmbedUrls: List<String> = emptyList(),
    val airDownloadUrls: List<String> = emptyList(),
    val hasFlashObjectTag: Boolean = false
)

data class SiteEntry(
    val title: String,
    val url: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class BrowserTab(
    val id: String,
    val title: String,
    val url: String,
    val lastDetection: DetectionResult? = null
)
