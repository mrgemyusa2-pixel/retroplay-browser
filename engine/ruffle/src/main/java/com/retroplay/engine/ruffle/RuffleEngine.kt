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

                // Prevent MzBrowser ReferenceError on 7road/Wartune pages
                if (typeof window.MzBrowser === 'undefined') {
                    window.MzBrowser = { isMzBrowser: function() { return false; } };
                }

                // Synchronous Flash plugin shim
                try {
                    var flashMime = {
                        type: "application/x-shockwave-flash",
                        suffixes: "swf",
                        description: "Shockwave Flash"
                    };
                    var flashPlugin = {
                        name: "Shockwave Flash",
                        description: "Shockwave Flash 32.0 r0",
                        filename: "pepflashplayer.dll",
                        length: 1,
                        0: flashMime
                    };
                    flashMime.enabledPlugin = flashPlugin;
                    var pluginsArr = [flashPlugin];
                    pluginsArr["Shockwave Flash"] = flashPlugin;
                    pluginsArr.namedItem = function(n) { return this[n] || null; };
                    var mimesArr = [flashMime];
                    mimesArr["application/x-shockwave-flash"] = flashMime;
                    mimesArr.namedItem = function(n) { return this[n] || null; };
                    Object.defineProperty(navigator, 'plugins', { get: function() { return pluginsArr; }, configurable: true });
                    Object.defineProperty(navigator, 'mimeTypes', { get: function() { return mimesArr; }, configurable: true });
                } catch (e) {}

                window.RufflePlayer = window.RufflePlayer || {};
                window.RufflePlayer.config = Object.assign({
                    publicPath: "$baseUrl",
                    autoplay: "on",
                    unmuteOverlay: "visible",
                    allowScriptAccess: true,
                    warnOnUnsupportedContent: true,
                    logLevel: "warn",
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
