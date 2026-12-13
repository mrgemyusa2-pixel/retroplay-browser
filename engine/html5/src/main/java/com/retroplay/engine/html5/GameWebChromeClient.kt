package com.retroplay.engine.html5

import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebView

class GameWebChromeClient(
    private val onProgressChangedCallback: (progress: Int) -> Unit,
    private val onTitleChangedCallback: (title: String) -> Unit,
    private val onEnterFullscreen: (view: View, callback: CustomViewCallback) -> Unit,
    private val onExitFullscreen: () -> Unit
) : WebChromeClient() {

    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        super.onProgressChanged(view, newProgress)
        onProgressChangedCallback(newProgress)
    }

    override fun onReceivedTitle(view: WebView?, title: String?) {
        super.onReceivedTitle(view, title)
        if (!title.isNullOrBlank()) {
            onTitleChangedCallback(title)
        }
    }

    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
        if (view != null && callback != null) {
            onEnterFullscreen(view, callback)
        } else {
            super.onShowCustomView(view, callback)
        }
    }

    override fun onHideCustomView() {
        onExitFullscreen()
        super.onHideCustomView()
    }
}
