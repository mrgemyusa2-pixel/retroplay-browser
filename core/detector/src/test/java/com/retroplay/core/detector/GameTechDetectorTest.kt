package com.retroplay.core.detector

import com.retroplay.core.model.DetectionConfidence
import com.retroplay.core.model.DomInspectionSignals
import com.retroplay.core.model.GameTechType
import org.junit.Assert.assertEquals
import org.junit.Test

class GameTechDetectorTest {

    private val detector = DefaultGameTechDetector()

    @Test
    fun `detects direct swf url with high confidence`() {
        val result = detector.detectFromUrlAndMime("https://example.com/games/castle.swf?v=1")
        assertEquals(GameTechType.FLASH_SWF, result.techType)
        assertEquals(DetectionConfidence.HIGH, result.confidence)
    }

    @Test
    fun `detects air package url with high confidence`() {
        val result = detector.detectFromUrlAndMime("https://example.com/client/app.air")
        assertEquals(GameTechType.ADOBE_AIR, result.techType)
        assertEquals(DetectionConfidence.HIGH, result.confidence)
    }

    @Test
    fun `detects html5 webgl game from dom signals`() {
        val result = detector.detectFromDomSignals(
            DomInspectionSignals(
                pageUrl = "https://example.com/play",
                hasCanvas = true,
                hasWebGl = true,
                hasAudioContext = true
            )
        )
        assertEquals(GameTechType.HTML5, result.techType)
        assertEquals(DetectionConfidence.HIGH, result.confidence)
    }

    @Test
    fun `returns unknown when no game signals exist`() {
        val result = detector.detectFromDomSignals(
            DomInspectionSignals(pageUrl = "https://example.com/")
        )
        assertEquals(GameTechType.UNKNOWN, result.techType)
        assertEquals(DetectionConfidence.LOW, result.confidence)
    }
}
