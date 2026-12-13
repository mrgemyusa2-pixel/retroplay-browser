package com.retroplay.engine.air

import android.content.Context

/**
 * Phase 3 Placeholder: Adobe AIR Runtime handler (https://airsdk.harman.com/).
 * Important: Adobe AIR is NOT Flash WebView and CANNOT run inside Ruffle.
 * Desktop .air / .exe mini-clients cannot run directly inside Android WebView.
 */
sealed class AirAvailabilityStatus {
    data class InstalledRuntimeFound(val packageName: String) : AirAvailabilityStatus()
    data object NotInstalledOrUnsupported : AirAvailabilityStatus()
}

interface AirRuntimeHandler {
    fun checkRuntimeAvailability(context: Context): AirAvailabilityStatus
}

class StubAirRuntimeHandler : AirRuntimeHandler {
    override fun checkRuntimeAvailability(context: Context): AirAvailabilityStatus {
        // Phase 3 will inspect installed HARMAN/Adobe AIR native packages on Android.
        return AirAvailabilityStatus.NotInstalledOrUnsupported
    }
}
