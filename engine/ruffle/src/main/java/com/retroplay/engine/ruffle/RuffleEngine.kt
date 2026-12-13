package com.retroplay.engine.ruffle

/**
 * Phase 2 Placeholder: Ruffle Flash Emulator integration.
 * Uses the official Ruffle self-hosted distribution (https://ruffle.rs/)
 * either from bundled APK assets or a user-configured Cloudflare Pages mirror.
 */
data class RuffleConfig(
    val enabled: Boolean = false,
    val assetBaseUrl: String = "https://appassets.androidplatform.net/assets/ruffle/"
)

interface RuffleEngine {
    fun isReady(): Boolean
    fun buildInjectionScript(config: RuffleConfig): String
}

class StubRuffleEngine : RuffleEngine {
    override fun isReady(): Boolean = false

    override fun buildInjectionScript(config: RuffleConfig): String {
        // Will be implemented in Phase 2 using official Ruffle self-hosted JS/WASM.
        return ""
    }
}
