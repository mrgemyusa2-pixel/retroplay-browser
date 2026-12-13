package com.retroplay.engine.html5

import android.graphics.Bitmap
import android.os.Build
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader

class GameWebViewClient(
    private val assetLoader: WebViewAssetLoader? = null,
    private val ruffleInjectionScript: String? = null,
    private val onPageStartedCallback: (url: String) -> Unit,
    private val onPageFinishedCallback: (url: String, title: String) -> Unit,
    private val onErrorCallback: (description: String, failingUrl: String) -> Unit,
    private val onRendererCrashCallback: () -> Unit,
    private val onHttpsUpgrade: ((upgradedUrl: String) -> Unit)? = null
) : WebViewClient() {

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?
    ): WebResourceResponse? {
        val url = request?.url ?: return super.shouldInterceptRequest(view, request)
        val response = assetLoader?.shouldInterceptRequest(url)
        if (response != null) {
            val headers = (response.responseHeaders ?: emptyMap()).toMutableMap()
            headers["Access-Control-Allow-Origin"] = "*"
            headers["Access-Control-Allow-Methods"] = "GET, OPTIONS"
            headers["Access-Control-Allow-Headers"] = "*"
            response.responseHeaders = headers
            return response
        }
        return super.shouldInterceptRequest(view, request)
    }

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        val uri = request?.url ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false

        if (scheme == "http") {
            val httpsUri = uri.buildUpon().scheme("https").build().toString()
            onHttpsUpgrade?.invoke(httpsUri)
            view?.loadUrl(httpsUri)
            return true
        }

        return scheme != "https"
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        if (!url.isNullOrBlank()) {
            onPageStartedCallback(url)
        }
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        if (view != null && !url.isNullOrBlank()) {
            if (!ruffleInjectionScript.isNullOrBlank()) {
                view.evaluateJavascript(ruffleInjectionScript, null)
            }
            onPageFinishedCallback(url, view.title.orEmpty().ifBlank { url })
            view.evaluateJavascript(DomInspectorScript.INSPECTION_JS, null)
        }
    }

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: WebResourceError?
    ) {
        super.onReceivedError(view, request, error)
        if (request?.isForMainFrame == true) {
            val desc = error?.description?.toString() ?: "تعذر تحميل الصفحة"
            val url = request.url?.toString().orEmpty()
            onErrorCallback(desc, url)
        }
    }

    override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
        val didCrash = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            detail?.didCrash() ?: true
        } else {
            true
        }
        if (didCrash) {
            onRendererCrashCallback()
        }
        return true
    }
}
