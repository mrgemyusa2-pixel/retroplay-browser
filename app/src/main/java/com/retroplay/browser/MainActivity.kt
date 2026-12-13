package com.retroplay.browser

import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.retroplay.browser.data.BrowserStorage
import com.retroplay.browser.databinding.ActivityMainBinding
import com.retroplay.browser.ui.SiteEntryAdapter
import com.retroplay.browser.ui.VirtualGamepadOverlay
import com.retroplay.core.detector.DefaultGameTechDetector
import com.retroplay.core.model.BrowserTab
import com.retroplay.core.model.DetectionResult
import com.retroplay.core.model.GameTechType
import com.retroplay.core.model.SiteEntry
import com.retroplay.engine.air.AndroidAirRuntimeHandler
import com.retroplay.engine.html5.DomInspectorBridge
import com.retroplay.engine.html5.DomInspectorScript
import com.retroplay.engine.html5.GameWebChromeClient
import com.retroplay.engine.html5.GameWebViewClient
import com.retroplay.engine.html5.Html5WebViewConfigurator
import com.retroplay.engine.ruffle.OfficialRuffleEngine
import com.retroplay.engine.ruffle.RuffleConfig
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var storage: BrowserStorage
    private lateinit var assetLoader: WebViewAssetLoader
    private lateinit var gamepadOverlay: VirtualGamepadOverlay

    private val detector = DefaultGameTechDetector()
    private val ruffleEngine = OfficialRuffleEngine()
    private val ruffleConfig = RuffleConfig(enabled = true)
    private val airHandler = AndroidAirRuntimeHandler()
    private val consoleLogs = ArrayDeque<String>()
    private var detectedIframeUrl: String? = null

    private lateinit var favoritesAdapter: SiteEntryAdapter
    private lateinit var recentAdapter: SiteEntryAdapter

    private data class TabSession(
        var meta: BrowserTab,
        val webView: WebView
    )

    private val tabs = mutableListOf<TabSession>()
    private var activeTabIndex = -1
    private var isManualFullscreen = false
    private var customFullscreenView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        storage = BrowserStorage(this)
        assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()
        gamepadOverlay = VirtualGamepadOverlay(this)

        setupHomeLists()
        setupListeners()
        setupBackNavigation()
        refreshHomeScreen()
    }

    private fun setupHomeLists() {
        favoritesAdapter = SiteEntryAdapter(
            onClick = { entry -> openUrlInBrowser(entry.url) },
            onRemove = { entry ->
                storage.removeFavorite(entry.url)
                refreshHomeScreen()
            }
        )
        recentAdapter = SiteEntryAdapter(
            onClick = { entry -> openUrlInBrowser(entry.url) },
            onRemove = { }
        )

        binding.favoritesRecycler.layoutManager = LinearLayoutManager(this)
        binding.favoritesRecycler.adapter = favoritesAdapter

        binding.recentRecycler.layoutManager = LinearLayoutManager(this)
        binding.recentRecycler.adapter = recentAdapter
    }

    private fun setupListeners() {
        binding.btnHomeOpen.setOnClickListener {
            openUrlInBrowser(binding.homeUrlInput.text.toString())
        }

        binding.homeUrlInput.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_GO ||
                (event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
            ) {
                openUrlInBrowser(binding.homeUrlInput.text.toString())
                true
            } else {
                false
            }
        }

        binding.btnReopenLastSession.setOnClickListener {
            storage.getLastSessionUrl()?.let { openUrlInBrowser(it) }
        }

        binding.btnHomeSettings.setOnClickListener { showAppSettingsDialog() }
        binding.btnHomeNav.setOnClickListener { showHomeScreen() }

        binding.browserUrlInput.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_GO ||
                (event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
            ) {
                openUrlInBrowser(binding.browserUrlInput.text.toString())
                true
            } else {
                false
            }
        }

        binding.btnBack.setOnClickListener {
            currentWebView()?.takeIf { it.canGoBack() }?.goBack()
        }
        binding.btnForward.setOnClickListener {
            currentWebView()?.takeIf { it.canGoForward() }?.goForward()
        }
        binding.btnReload.setOnClickListener {
            currentWebView()?.reload()
        }
        binding.btnFullscreen.setOnClickListener { toggleManualFullscreen() }
        binding.btnExitFullscreen.setOnClickListener { exitAllFullscreen() }
        binding.btnGameSettings.setOnClickListener { showGameSettingsDialog() }

        binding.btnControls.setOnClickListener {
            if (gamepadOverlay.visibility == View.GONE) {
                gamepadOverlay.visibility = View.VISIBLE
                Toast.makeText(this, "تم إظهار لوحة التحكم (اضغط الزر مجدداً للتخصيص أو الإخفاء)", Toast.LENGTH_SHORT).show()
            } else {
                showControlsMenuDialog()
            }
        }

        binding.btnFavoriteToggle.setOnClickListener { toggleCurrentFavorite() }
        binding.btnTabs.setOnClickListener { showTabsDialog() }
    }

    private fun showControlsMenuDialog() {
        val options = arrayOf(
            "إخفاء لوحة التحكم",
            "وضع تحريك الأزرار (${if (gamepadOverlay.isEditMode) "مفعل - اضغط للإيقاف" else "معطل - اضغط للتفعيل"})",
            "تعديل الحجم والشفافية"
        )
        AlertDialog.Builder(this)
            .setTitle("إعدادات لوحة التحكم")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> {
                        gamepadOverlay.isEditMode = false
                        gamepadOverlay.visibility = View.GONE
                    }
                    1 -> gamepadOverlay.isEditMode = !gamepadOverlay.isEditMode
                    2 -> showGamepadAppearanceDialog()
                }
            }
            .setNegativeButton("إغلاق", null)
            .show()
    }

    private fun showGamepadAppearanceDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 32, 48, 16)
        }
        val sizeLabel = TextView(this).apply {
            text = "حجم الأزرار: ${(gamepadOverlay.getControlScale() * 100).toInt()}%"
        }
        val sizeSeek = SeekBar(this).apply {
            max = 70
            progress = ((gamepadOverlay.getControlScale() - 0.7f) * 100).toInt().coerceIn(0, 70)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val scale = 0.7f + (p / 100f)
                    gamepadOverlay.setControlScale(scale)
                    sizeLabel.text = "حجم الأزرار: ${(scale * 100).toInt()}%"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        val alphaLabel = TextView(this).apply {
            text = "الشفافية: ${(gamepadOverlay.getControlAlpha() * 100).toInt()}%"
            setPadding(0, 24, 0, 0)
        }
        val alphaSeek = SeekBar(this).apply {
            max = 70
            progress = ((gamepadOverlay.getControlAlpha() - 0.3f) * 100).toInt().coerceIn(0, 70)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val alpha = 0.3f + (p / 100f)
                    gamepadOverlay.setControlAlpha(alpha)
                    alphaLabel.text = "الشفافية: ${(alpha * 100).toInt()}%"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        layout.addView(sizeLabel)
        layout.addView(sizeSeek)
        layout.addView(alphaLabel)
        layout.addView(alphaSeek)

        AlertDialog.Builder(this)
            .setTitle("تخصيص لوحة التحكم")
            .setView(layout)
            .setPositiveButton("تم", null)
            .show()
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (customFullscreenView != null || isManualFullscreen) {
                    exitAllFullscreen()
                    return
                }
                if (binding.browserContainer.visibility == View.VISIBLE) {
                    val webView = currentWebView()
                    if (webView != null && webView.canGoBack()) {
                        webView.goBack()
                    } else {
                        showHomeScreen()
                    }
                    return
                }
                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
            }
        })
    }

    private fun refreshHomeScreen() {
        val favs = storage.getFavorites()
        favoritesAdapter.submitList(favs)
        binding.emptyFavoritesText.visibility = if (favs.isEmpty()) View.VISIBLE else View.GONE

        val recent = storage.getHistory()
        recentAdapter.submitList(recent)
        binding.emptyRecentText.visibility = if (recent.isEmpty()) View.VISIBLE else View.GONE

        val lastUrl = storage.getLastSessionUrl()
        binding.btnReopenLastSession.visibility =
            if (lastUrl.isNullOrBlank()) View.GONE else View.VISIBLE
    }

    private fun showHomeScreen() {
        exitAllFullscreen()
        binding.browserContainer.visibility = View.GONE
        binding.homeContainer.visibility = View.VISIBLE
        refreshHomeScreen()
    }

    private fun showBrowserScreen() {
        binding.homeContainer.visibility = View.GONE
        binding.browserContainer.visibility = View.VISIBLE
    }

    private fun openUrlInBrowser(rawInput: String, newTab: Boolean = false) {
        val normalizedUrl = normalizeUrl(rawInput)
        if (normalizedUrl.isBlank()) {
            Toast.makeText(this, "يرجى إدخال رابط صحيح", Toast.LENGTH_SHORT).show()
            return
        }

        hideKeyboard()
        showBrowserScreen()

        if (tabs.isEmpty() || newTab) {
            if (tabs.size >= MAX_TABS) {
                Toast.makeText(this, "الحد الأقصى $MAX_TABS تبويبات للحفاظ على الذاكرة", Toast.LENGTH_SHORT).show()
                switchToTab(activeTabIndex.coerceAtLeast(0))
            } else {
                createAndSelectTab(normalizedUrl)
                return
            }
        }

        val session = tabs[activeTabIndex]
        val preDetection = detector.detectFromUrlAndMime(normalizedUrl)
        updateTechBadge(session, preDetection)
        if (preDetection.techType == GameTechType.ADOBE_AIR) {
            showAirGuidanceDialog(normalizedUrl)
        }
        binding.browserUrlInput.setText(normalizedUrl)
        session.webView.loadUrl(normalizedUrl)
    }

    private fun createAndSelectTab(initialUrl: String) {
        val webView = buildConfiguredWebView()
        val tabId = UUID.randomUUID().toString()
        val session = TabSession(
            meta = BrowserTab(id = tabId, title = initialUrl, url = initialUrl),
            webView = webView
        )
        tabs.add(session)
        switchToTab(tabs.lastIndex)
        val preDetection = detector.detectFromUrlAndMime(initialUrl)
        updateTechBadge(session, preDetection)
        if (preDetection.techType == GameTechType.ADOBE_AIR) {
            showAirGuidanceDialog(initialUrl)
        }
        webView.loadUrl(initialUrl)
    }

    private fun switchToTab(index: Int) {
        if (index !in tabs.indices) return
        activeTabIndex = index
        val session = tabs[index]

        binding.webViewHost.removeAllViews()
        binding.webViewHost.addView(
            session.webView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        binding.webViewHost.addView(
            gamepadOverlay,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        gamepadOverlay.targetWebView = session.webView
        session.webView.requestFocus()

        binding.browserUrlInput.setText(session.meta.url)
        updateFavoriteIcon(session.meta.url)
        session.meta.lastDetection?.let { updateTechBadge(session, it) }
    }

    private fun buildConfiguredWebView(): WebView {
        val webView = WebView(this)
        webView.isFocusable = true
        webView.isFocusableInTouchMode = true
        Html5WebViewConfigurator.configure(webView, storage.desktopUserAgent)

        val ruffleScript = ruffleEngine.buildInjectionScript(ruffleConfig)
        if (ruffleScript.isNotBlank() &&
            WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
        ) {
            WebViewCompat.addDocumentStartJavaScript(webView, ruffleScript, setOf("*"))
        }

        webView.addJavascriptInterface(
            DomInspectorBridge(
                onSignalsReceived = { signals ->
                    runOnUiThread {
                        val current = tabs.getOrNull(activeTabIndex) ?: return@runOnUiThread
                        val result = detector.detectFromDomSignals(signals)
                        updateTechBadge(current, result)
                        if (result.techType == GameTechType.ADOBE_AIR) {
                            showAirGuidanceDialog(result.detectedResourceUrls.firstOrNull())
                        }
                    }
                },
                onIframeDetected = { iframeUrl ->
                    runOnUiThread {
                        detectedIframeUrl = iframeUrl
                        Toast.makeText(
                            this,
                            "تم رصد إطار لعبة داخلي — افتحه من إعدادات اللعبة",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            ),
            DomInspectorScript.JS_BRIDGE_NAME
        )

        webView.webViewClient = GameWebViewClient(
            assetLoader = assetLoader,
            ruffleInjectionScript = ruffleScript,
            onPageStartedCallback = { url ->
                runOnUiThread {
                    consoleLogs.clear()
                    detectedIframeUrl = null
                    binding.browserUrlInput.setText(url)
                    storage.saveLastSessionUrl(url)
                    tabs.getOrNull(activeTabIndex)?.let {
                        it.meta = it.meta.copy(url = url)
                    }
                    updateFavoriteIcon(url)
                }
            },
            onPageFinishedCallback = { url, title ->
                runOnUiThread {
                    binding.pageProgressBar.visibility = View.GONE
                    tabs.getOrNull(activeTabIndex)?.let {
                        it.meta = it.meta.copy(url = url, title = title)
                    }
                    storage.addHistory(SiteEntry(title = title, url = url))
                    updateFavoriteIcon(url)
                }
            },
            onErrorCallback = { desc, failingUrl ->
                runOnUiThread {
                    Toast.makeText(this, "خطأ في التحميل: $desc ($failingUrl)", Toast.LENGTH_LONG).show()
                }
            },
            onRendererCrashCallback = {
                runOnUiThread {
                    Toast.makeText(this, "توقف محرك الصفحة، جاري إعادة الإنشاء بأمان...", Toast.LENGTH_SHORT).show()
                    recoverCrashedActiveTab()
                }
            }
        )

        webView.webChromeClient = GameWebChromeClient(
            onProgressChangedCallback = { progress ->
                binding.pageProgressBar.visibility = if (progress in 1..99) View.VISIBLE else View.GONE
                binding.pageProgressBar.progress = progress
            },
            onTitleChangedCallback = { title ->
                tabs.getOrNull(activeTabIndex)?.let {
                    it.meta = it.meta.copy(title = title)
                }
            },
            onEnterFullscreen = { view, callback ->
                customFullscreenView = view
                customViewCallback = callback
                binding.fullscreenContainer.removeAllViews()
                binding.fullscreenContainer.addView(view)
                binding.fullscreenContainer.visibility = View.VISIBLE
                binding.btnExitFullscreen.visibility = View.VISIBLE
                applySystemFullscreen(true)
            },
            onExitFullscreen = {
                exitCustomFullscreenOnly()
            },
            onConsoleLogCallback = { msg ->
                runOnUiThread {
                    if (consoleLogs.size >= 25) consoleLogs.removeFirst()
                    consoleLogs.addLast(msg)
                }
            }
        )

        return webView
    }

    private fun showAirGuidanceDialog(detectedUrl: String?) {
        val status = airHandler.checkRuntimeAvailability(this)
        val msg = airHandler.buildGuidanceMessage(status, detectedUrl)
        AlertDialog.Builder(this)
            .setTitle("دعم Adobe AIR")
            .setMessage(msg)
            .setPositiveButton("حسناً", null)
            .show()
    }

    private fun recoverCrashedActiveTab() {
        val oldSession = tabs.getOrNull(activeTabIndex) ?: return
        val lastUrl = oldSession.meta.url
        oldSession.webView.destroy()
        val freshWebView = buildConfiguredWebView()
        tabs[activeTabIndex] = oldSession.copy(webView = freshWebView)
        switchToTab(activeTabIndex)
        freshWebView.loadUrl(lastUrl)
    }

    private fun updateTechBadge(session: TabSession, result: DetectionResult) {
        session.meta = session.meta.copy(lastDetection = result)
        val badgeText = "التقنية: ${result.techType.displayNameAr} (${result.confidence.labelAr})"
        binding.techBadgeBar.text = badgeText
    }

    private fun toggleCurrentFavorite() {
        val session = tabs.getOrNull(activeTabIndex) ?: return
        val url = session.meta.url
        if (storage.isFavorite(url)) {
            storage.removeFavorite(url)
            Toast.makeText(this, "تمت الإزالة من المفضلة", Toast.LENGTH_SHORT).show()
        } else {
            storage.addFavorite(SiteEntry(title = session.meta.title, url = url))
            Toast.makeText(this, "تمت الإضافة إلى المفضلة", Toast.LENGTH_SHORT).show()
        }
        updateFavoriteIcon(url)
    }

    private fun updateFavoriteIcon(url: String) {
        val icon = if (storage.isFavorite(url)) {
            android.R.drawable.btn_star_big_on
        } else {
            android.R.drawable.btn_star_big_off
        }
        binding.btnFavoriteToggle.setImageResource(icon)
    }

    private fun showTabsDialog() {
        val titles = tabs.mapIndexed { idx, tab ->
            val prefix = if (idx == activeTabIndex) "● " else ""
            "$prefix${tab.meta.title.ifBlank { tab.meta.url }}"
        }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("التبويبات المفتوحة (${tabs.size}/$MAX_TABS)")
            .setItems(titles) { _, which ->
                switchToTab(which)
            }
            .setPositiveButton("تبويب جديد") { _, _ ->
                openUrlInBrowser("https://html5games.com", newTab = true)
            }
            .setNegativeButton("إغلاق الحالي") { _, _ ->
                closeActiveTab()
            }
            .show()
    }

    private fun closeActiveTab() {
        if (activeTabIndex !in tabs.indices) return
        val removed = tabs.removeAt(activeTabIndex)
        removed.webView.destroy()
        if (tabs.isEmpty()) {
            activeTabIndex = -1
            showHomeScreen()
        } else {
            switchToTab((activeTabIndex - 1).coerceAtLeast(0))
        }
    }

    private fun showGameSettingsDialog() {
        val session = tabs.getOrNull(activeTabIndex)
        val detection = session?.meta?.lastDetection
        val iframeUrl = detectedIframeUrl
        val info = buildString {
            append("التقنية المكتشفة: ${detection?.techType?.displayNameAr ?: "غير محدد"}\n")
            append("مستوى الثقة: ${detection?.confidence?.labelAr ?: "-"}\n")
            append("السبب: ${detection?.reason ?: "لم يكتمل الفحص بعد"}\n\n")
            if (!iframeUrl.isNullOrBlank()) {
                append("تم رصد إطار لعبة داخلي جاهز للفتح المباشر.\n\n")
            }
            append("وضع سطح المكتب (Desktop UA): ${if (storage.desktopUserAgent) "مفعل" else "معطل"}")
        }

        val builder = AlertDialog.Builder(this)
            .setTitle("إعدادات اللعبة والصفحة")
            .setMessage(info)

        if (!iframeUrl.isNullOrBlank()) {
            builder.setPositiveButton("فتح إطار اللعبة مباشرة") { _, _ ->
                openUrlInBrowser(iframeUrl)
            }
            builder.setNeutralButton("تبديل وضع سطح المكتب") { _, _ ->
                storage.desktopUserAgent = !storage.desktopUserAgent
                session?.webView?.let {
                    Html5WebViewConfigurator.configure(it, storage.desktopUserAgent)
                    it.reload()
                }
            }
        } else {
            builder.setPositiveButton("تبديل وضع سطح المكتب") { _, _ ->
                storage.desktopUserAgent = !storage.desktopUserAgent
                session?.webView?.let {
                    Html5WebViewConfigurator.configure(it, storage.desktopUserAgent)
                    it.reload()
                }
            }
            builder.setNeutralButton("مسح بيانات الموقع") { _, _ ->
                session?.webView?.clearCache(true)
                Html5WebViewConfigurator.clearAllCookies {
                    runOnUiThread {
                        Toast.makeText(this, "تم مسح الكوكيز والذاكرة المؤقتة", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        builder.setNegativeButton("سجل الأخطاء (Console)") { _, _ ->
            val logText = if (consoleLogs.isEmpty()) {
                "لا توجد رسائل مسجلة في الـ Console حتى الآن."
            } else {
                consoleLogs.joinToString("\n\n")
            }
            AlertDialog.Builder(this)
                .setTitle("سجل أخطاء Ruffle / الصفحة")
                .setMessage(logText)
                .setPositiveButton("إغلاق", null)
                .show()
        }
        builder.show()
    }

    private fun showAppSettingsDialog() {
        val airStatus = airHandler.checkRuntimeAvailability(this)
        val airLabel = if (airStatus is com.retroplay.engine.air.AirAvailabilityStatus.InstalledRuntimeFound) {
            "متوفر (${airStatus.packageName})"
        } else {
            "غير مثبت على الجهاز"
        }

        val options = arrayOf(
            "تبديل وضع سطح المكتب الافتراضي (${if (storage.desktopUserAgent) "مفعل" else "معطل"})",
            "مسح سجل التصفح",
            "مسح جميع ملفات تعريف الارتباط (Cookies)",
            "حالة المحركات (المرحلة 4)"
        )
        AlertDialog.Builder(this)
            .setTitle("إعدادات RetroPlay Browser")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> {
                        storage.desktopUserAgent = !storage.desktopUserAgent
                        Toast.makeText(this, "تم تحديث وضع سطح المكتب", Toast.LENGTH_SHORT).show()
                    }
                    1 -> {
                        storage.clearHistory()
                        refreshHomeScreen()
                        Toast.makeText(this, "تم مسح سجل التصفح", Toast.LENGTH_SHORT).show()
                    }
                    2 -> {
                        Html5WebViewConfigurator.clearAllCookies {
                            runOnUiThread {
                                Toast.makeText(this, "تم مسح جميع الكوكيز", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    3 -> {
                        AlertDialog.Builder(this)
                            .setTitle("حالة المحركات")
                            .setMessage(
                                "• محرك HTML5 / WebGL (WebView): مفعل\n" +
                                    "• محرك Ruffle (Flash): مفعل (نسخة رسمية مدمجة)\n" +
                                    "• نظام اكتشاف التقنية: مفعل\n" +
                                    "• معالج Adobe AIR: مفعل ($airLabel)\n" +
                                    "• لوحة التحكم الافتراضية + USB/BT: مفعلة"
                            )
                            .setPositiveButton("حسناً", null)
                            .show()
                    }
                }
            }
            .setNegativeButton("إغلاق", null)
            .show()
    }

    private fun toggleManualFullscreen() {
        isManualFullscreen = !isManualFullscreen
        binding.topBar.visibility = if (isManualFullscreen) View.GONE else View.VISIBLE
        binding.bottomBar.visibility = if (isManualFullscreen) View.GONE else View.VISIBLE
        binding.techBadgeBar.visibility = if (isManualFullscreen) View.GONE else View.VISIBLE
        binding.btnExitFullscreen.visibility = if (isManualFullscreen) View.VISIBLE else View.GONE
        applySystemFullscreen(isManualFullscreen)
    }

    private fun exitCustomFullscreenOnly() {
        customFullscreenView?.let {
            binding.fullscreenContainer.removeAllViews()
            binding.fullscreenContainer.visibility = View.GONE
            customViewCallback?.onCustomViewHidden()
        }
        customFullscreenView = null
        customViewCallback = null
        if (!isManualFullscreen) {
            binding.btnExitFullscreen.visibility = View.GONE
            applySystemFullscreen(false)
        }
    }

    private fun exitAllFullscreen() {
        exitCustomFullscreenOnly()
        if (isManualFullscreen) {
            toggleManualFullscreen()
        }
    }

    private fun applySystemFullscreen(enable: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (enable) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun normalizeUrl(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith("https://", ignoreCase = true)) return trimmed
        if (trimmed.startsWith("http://", ignoreCase = true)) {
            return "https://" + trimmed.removePrefix("http://").removePrefix("HTTP://")
        }
        return if (trimmed.contains(".") && !trimmed.contains(" ")) {
            "https://$trimmed"
        } else {
            "https://www.google.com/search?q=${trimmed.replace(" ", "+")}"
        }
    }

    private fun currentWebView(): WebView? = tabs.getOrNull(activeTabIndex)?.webView

    private fun hideKeyboard() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
        currentFocus?.let { imm?.hideSoftInputFromWindow(it.windowToken, 0) }
    }

    override fun onDestroy() {
        tabs.forEach { it.webView.destroy() }
        tabs.clear()
        super.onDestroy()
    }

    companion object {
        private const val MAX_TABS = 5
    }
}
