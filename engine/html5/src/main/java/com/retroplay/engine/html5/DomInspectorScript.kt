package com.retroplay.engine.html5

import android.webkit.JavascriptInterface
import com.retroplay.core.model.DomInspectionSignals
import org.json.JSONObject

object DomInspectorScript {
    const val JS_BRIDGE_NAME = "RetroPlayBridge"

    val INSPECTION_JS = """
        (function() {
            try {
                var canvases = document.querySelectorAll('canvas');
                var hasCanvas = canvases.length > 0;
                var hasWebGl = false;
                for (var i = 0; i < canvases.length; i++) {
                    try {
                        if (canvases[i].getContext('webgl') || canvases[i].getContext('webgl2') || canvases[i].getContext('experimental-webgl')) {
                            hasWebGl = true;
                            break;
                        }
                    } catch (e) {}
                }
                var hasAudioContext = !!(window.AudioContext || window.webkitAudioContext);

                var swfUrls = [];
                var airUrls = [];
                var hasFlashObjectTag = false;

                var objects = document.querySelectorAll('object, embed');
                for (var j = 0; j < objects.length; j++) {
                    var el = objects[j];
                    var type = (el.getAttribute('type') || '').toLowerCase();
                    var src = el.getAttribute('src') || el.getAttribute('data') || '';
                    if (type.indexOf('shockwave-flash') !== -1) {
                        hasFlashObjectTag = true;
                    }
                    if (src.toLowerCase().indexOf('.swf') !== -1) {
                        swfUrls.push(src);
                    }
                }

                var links = document.querySelectorAll('a[href]');
                for (var k = 0; k < links.length; k++) {
                    var href = links[k].getAttribute('href') || '';
                    var lower = href.toLowerCase();
                    if (lower.indexOf('.air') !== -1) {
                        airUrls.push(href);
                    }
                }

                var iframes = document.querySelectorAll('iframe[src]');
                var gameIframeUrl = '';
                for (var m = 0; m < iframes.length; m++) {
                    var fsrc = iframes[m].getAttribute('src') || '';
                    if (fsrc.indexOf('http') === 0 && fsrc.indexOf('google') === -1 && fsrc.indexOf('facebook') === -1) {
                        gameIframeUrl = fsrc;
                        break;
                    }
                }
                if (gameIframeUrl && window.$JS_BRIDGE_NAME && window.$JS_BRIDGE_NAME.onGameIframeDetected) {
                    window.$JS_BRIDGE_NAME.onGameIframeDetected(gameIframeUrl);
                }

                var payload = JSON.stringify({
                    pageUrl: window.location.href || '',
                    hasCanvas: hasCanvas,
                    hasWebGl: hasWebGl,
                    hasAudioContext: hasAudioContext,
                    swfEmbedUrls: swfUrls.slice(0, 10),
                    airDownloadUrls: airUrls.slice(0, 10),
                    hasFlashObjectTag: hasFlashObjectTag
                });

                if (window.$JS_BRIDGE_NAME && window.$JS_BRIDGE_NAME.onDomInspected) {
                    window.$JS_BRIDGE_NAME.onDomInspected(payload);
                }
            } catch (err) {}
        })();
    """.trimIndent()
}

class DomInspectorBridge(
    private val onSignalsReceived: (DomInspectionSignals) -> Unit,
    private val onIframeDetected: ((String) -> Unit)? = null
) {
    @JavascriptInterface
    fun onDomInspected(jsonPayload: String) {
        runCatching {
            val obj = JSONObject(jsonPayload)
            val swfList = mutableListOf<String>()
            val swfArr = obj.optJSONArray("swfEmbedUrls")
            if (swfArr != null) {
                for (i in 0 until swfArr.length()) {
                    swfList.add(swfArr.optString(i))
                }
            }
            val airList = mutableListOf<String>()
            val airArr = obj.optJSONArray("airDownloadUrls")
            if (airArr != null) {
                for (i in 0 until airArr.length()) {
                    airList.add(airArr.optString(i))
                }
            }
            DomInspectionSignals(
                pageUrl = obj.optString("pageUrl", ""),
                hasCanvas = obj.optBoolean("hasCanvas", false),
                hasWebGl = obj.optBoolean("hasWebGl", false),
                hasAudioContext = obj.optBoolean("hasAudioContext", false),
                swfEmbedUrls = swfList,
                airDownloadUrls = airList,
                hasFlashObjectTag = obj.optBoolean("hasFlashObjectTag", false)
            )
        }.onSuccess { signals ->
            onSignalsReceived(signals)
        }
    }

    @JavascriptInterface
    fun onGameIframeDetected(iframeUrl: String) {
        if (iframeUrl.isNotBlank()) {
            onIframeDetected?.invoke(iframeUrl)
        }
    }
}
