package com.retroplay.engine.ruffle

data class RuffleConfig(
    val enabled: Boolean = true,
    val assetBaseUrl: String = "https://appassets.androidplatform.net/assets/ruffle/"
)

interface RuffleEngine {
    fun isReady(): Boolean
    fun buildInjectionScript(config: RuffleConfig): String
}

class OfficialRuffleEngine : RuffleEngine {
    override fun isReady(): Boolean = true

    override fun buildInjectionScript(config: RuffleConfig): String {
        if (!config.enabled) return ""
        val baseUrl = config.assetBaseUrl.trimEnd('/') + "/"
        return """
            (function() {
                if (window.__retroplayRuffleInjected) return;
                window.__retroplayRuffleInjected = true;

                window.RufflePlayer = window.RufflePlayer || {};
                window.RufflePlayer.config = Object.assign({
                    publicPath: "$baseUrl",
                    autoplay: "on",
                    unmuteOverlay: "visible",
                    allowScriptAccess: true,
                    letterbox: "on",
                    openUrlMode: "allow"
                }, window.RufflePlayer.config || {});

                function injectRuffleScript() {
                    var target = document.head || document.documentElement;
                    if (!target) {
                        setTimeout(injectRuffleScript, 10);
                        return;
                    }
                    if (document.querySelector('script[data-retroplay-ruffle="1"]')) return;
                    var s = document.createElement('script');
                    s.src = "${baseUrl}ruffle.js";
                    s.setAttribute('data-retroplay-ruffle', '1');
                    target.insertBefore(s, target.firstChild);
                }
                injectRuffleScript();
            })();
        """.trimIndent()
    }
}
