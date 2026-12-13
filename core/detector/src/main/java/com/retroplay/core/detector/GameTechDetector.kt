package com.retroplay.core.detector

import com.retroplay.core.model.DetectionConfidence
import com.retroplay.core.model.DetectionResult
import com.retroplay.core.model.DomInspectionSignals
import com.retroplay.core.model.GameTechType

interface GameTechDetector {
    fun detectFromUrlAndMime(url: String, mimeType: String? = null): DetectionResult
    fun detectFromDomSignals(signals: DomInspectionSignals): DetectionResult
}

/**
 * Deterministic game technology detector.
 * Never guesses randomly; always returns an explicit reason and confidence level.
 */
class DefaultGameTechDetector : GameTechDetector {

    override fun detectFromUrlAndMime(url: String, mimeType: String?): DetectionResult {
        val cleanUrl = url.trim().lowercase()
        val cleanMime = mimeType?.trim()?.lowercase().orEmpty()

        if (cleanUrl.endsWith(".swf") || cleanUrl.contains(".swf?") ||
            cleanMime == "application/x-shockwave-flash"
        ) {
            return DetectionResult(
                techType = GameTechType.FLASH_SWF,
                confidence = DetectionConfidence.HIGH,
                reason = "تم رصد ملف أو نوع MIME خاص بـ Flash (SWF).",
                detectedResourceUrls = listOf(url)
            )
        }

        if (cleanUrl.endsWith(".air") || cleanUrl.contains(".air?") ||
            cleanMime == "application/vnd.adobe.air-application-installer-package+zip"
        ) {
            return DetectionResult(
                techType = GameTechType.ADOBE_AIR,
                confidence = DetectionConfidence.HIGH,
                reason = "تم رصد حزمة تثبيت Adobe AIR (.air).",
                detectedResourceUrls = listOf(url)
            )
        }

        return DetectionResult(
            techType = GameTechType.UNKNOWN,
            confidence = DetectionConfidence.LOW,
            reason = "الرابط لا يحدد تقنية اللعبة بشكل مباشر؛ يلزم فحص محتوى الصفحة بعد التحميل."
        )
    }

    override fun detectFromDomSignals(signals: DomInspectionSignals): DetectionResult {
        // 1. Direct Adobe AIR links
        if (signals.airDownloadUrls.isNotEmpty()) {
            return DetectionResult(
                techType = GameTechType.ADOBE_AIR,
                confidence = DetectionConfidence.HIGH,
                reason = "الصفحة تحتوي على روابط لحزم Adobe AIR مستقلة.",
                detectedResourceUrls = signals.airDownloadUrls
            )
        }

        // 2. Flash SWF embeds or object tags
        if (signals.swfEmbedUrls.isNotEmpty() || signals.hasFlashObjectTag) {
            val confidence = if (signals.swfEmbedUrls.isNotEmpty()) {
                DetectionConfidence.HIGH
            } else {
                DetectionConfidence.MEDIUM
            }
            return DetectionResult(
                techType = GameTechType.FLASH_SWF,
                confidence = confidence,
                reason = if (signals.swfEmbedUrls.isNotEmpty()) {
                    "تم اكتشاف ملفات SWF مضمنة داخل الصفحة (${signals.swfEmbedUrls.size})."
                } else {
                    "تم اكتشاف وسوم Flash (<object>/<embed>) دون رابط SWF مباشر."
                },
                detectedResourceUrls = signals.swfEmbedUrls
            )
        }

        // 3. HTML5 Canvas / WebGL
        if (signals.hasWebGl || signals.hasCanvas) {
            val confidence = if (signals.hasWebGl || (signals.hasCanvas && signals.hasAudioContext)) {
                DetectionConfidence.HIGH
            } else {
                DetectionConfidence.MEDIUM
            }
            val details = buildList {
                if (signals.hasWebGl) add("WebGL")
                if (signals.hasCanvas) add("HTML5 Canvas")
                if (signals.hasAudioContext) add("WebAudio")
            }.joinToString(" + ")

            return DetectionResult(
                techType = GameTechType.HTML5,
                confidence = confidence,
                reason = "تم اكتشاف عناصر ألعاب متصفح حديثة ($details)."
            )
        }

        // 4. Fallback to standard browsing
        return DetectionResult(
            techType = GameTechType.UNKNOWN,
            confidence = DetectionConfidence.LOW,
            reason = "لم يتم رصد عناصر Flash أو Canvas/WebGL نشطة؛ يتم العرض كصفحة ويب قياسية."
        )
    }
}
