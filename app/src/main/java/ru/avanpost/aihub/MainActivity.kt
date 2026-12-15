package ru.avanpost.aihub

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

data class AiTab(
    val id: String,
    val title: String,
    val shortRole: String,
    val description: String,
    val url: String
)

class MainActivity : AppCompatActivity() {

    private val tabs = listOf(
        AiTab(
            id = "jules",
            title = "Жюль",
            shortRole = "Логика и баги",
            description = "Google Jules — основной агент для сложных задач: баги синхронизации, серверная часть, правки в нескольких файлах. Читает AGENTS.md и создаёт Pull Request.",
            url = "https://jules.google.com"
        ),
        AiTab(
            id = "github",
            title = "Copilot",
            shortRole = "Правки и PR",
            description = "GitHub + Copilot Free — просмотр кода, точечные правки через Issues и принятие Pull Request (кнопка Merge). Чётко видно, какие строчки изменились.",
            url = "https://github.com/DimDim1342/avanpost_fab"
        ),
        AiTab(
            id = "bolt",
            title = "Болт",
            shortRole = "Дизайн и UI",
            description = "Bolt.new — кнопки, цвета, модалки и вёрстка с живым превью экрана. После правок в других сервисах открывай по ссылке заново, чтобы подтянуть свежий main.",
            url = "https://bolt.new/~/github.com/DimDim1342/avanpost_fab"
        ),
        AiTab(
            id = "chatgpt",
            title = "ChatGPT",
            shortRole = "Тексты и идеи",
            description = "ChatGPT / Codex — идеи новых фич, разбор ошибок из логов Render, написание промптов и текстов для отряда.",
            url = "https://chatgpt.com"
        ),
        AiTab(
            id = "render",
            title = "Рендер",
            shortRole = "Статус сайта",
            description = "Render.com — статус сборки, логи и кнопка Rollback (откат в 1 клик, если новая версия сломалась). Здесь же проверяется живой сайт.",
            url = "https://dashboard.render.com"
        )
    )

    private val bgCarbon = Color.parseColor("#070B0D")
    private val bgSurface = Color.parseColor("#0E1417")
    private val bgElevated = Color.parseColor("#151D22")
    private val borderColor = Color.parseColor("#232F36")
    private val neonGreen = Color.parseColor("#0BFF11")
    private val textPrimary = Color.parseColor("#FFFFFF")
    private val textSecondary = Color.parseColor("#A7B5BC")

    private val chromeUserAgent =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private val webViews = arrayOfNulls<WebView>(5)
    private val tabButtons = mutableListOf<LinearLayout>()
    private val tabTitleViews = mutableListOf<TextView>()
    private val tabRoleViews = mutableListOf<TextView>()
    private val tabIndicators = mutableListOf<View>()

    private lateinit var webContainer: FrameLayout
    private lateinit var headerTitle: TextView
    private lateinit var headerSubtitle: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var guideOverlay: FrameLayout

    private var activeIndex = 0
    private var filePathCallback: ValueCallback<Array<Uri>>? = null

    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            filePathCallback?.onReceiveValue(uris)
            filePathCallback = null
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = bgSurface
        window.navigationBarColor = bgSurface

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgCarbon)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Top Bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(bgSurface)
            setPadding(dp(12), dp(8), dp(10), dp(8))
        }

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        headerTitle = TextView(this).apply {
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        headerSubtitle = TextView(this).apply {
            setTextColor(neonGreen)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        titleCol.addView(headerTitle)
        titleCol.addView(headerSubtitle)
        topBar.addView(titleCol)

        topBar.addView(makeActionBtn("◀") { currentWebView()?.takeIf { it.canGoBack() }?.goBack() })
        topBar.addView(makeActionBtn("↻") { currentWebView()?.reload() })
        topBar.addView(makeActionBtn("⌂") { currentWebView()?.loadUrl(tabs[activeIndex].url) })
        topBar.addView(makeActionBtn("?", highlight = true) { toggleGuide(true) })

        root.addView(topBar)
        root.addView(makeDivider())

        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
            progressDrawable.setTint(neonGreen)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(2))
        }
        root.addView(progressBar)

        // Center Frame: WebViews + Guide Overlay
        val centerFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        webContainer = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        centerFrame.addView(webContainer)

        guideOverlay = buildGuideOverlay()
        guideOverlay.visibility = View.GONE
        centerFrame.addView(guideOverlay)

        root.addView(centerFrame)
        root.addView(makeDivider())

        // Bottom Tabs
        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(bgSurface)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        tabs.forEachIndexed { idx, tab ->
            val btn = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setPadding(dp(2), 0, dp(2), dp(8))
                setOnClickListener {
                    toggleGuide(false)
                    selectTab(idx)
                }
            }

            val indicator = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3))
            }
            val titleTv = TextView(this).apply {
                text = tab.title
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(6), 0, dp(1))
            }
            val roleTv = TextView(this).apply {
                text = tab.shortRole
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }

            btn.addView(indicator)
            btn.addView(titleTv)
            btn.addView(roleTv)
            bottomBar.addView(btn)

            tabButtons.add(btn)
            tabIndicators.add(indicator)
            tabTitleViews.add(titleTv)
            tabRoleViews.add(roleTv)
        }

        root.addView(bottomBar)
        setContentView(root)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (guideOverlay.visibility == View.VISIBLE) {
                    toggleGuide(false)
                    return
                }
                val wv = currentWebView()
                if (wv != null && wv.canGoBack()) {
                    wv.goBack()
                } else {
                    finish()
                }
            }
        })

        selectTab(0)
    }

    private fun selectTab(index: Int) {
        activeIndex = index
        val tab = tabs[index]
        headerTitle.text = tab.title
        headerSubtitle.text = tab.shortRole

        for (i in tabs.indices) {
            val selected = i == index
            tabIndicators[i].setBackgroundColor(if (selected) neonGreen else Color.TRANSPARENT)
            tabTitleViews[i].setTextColor(if (selected) textPrimary else textSecondary)
            tabRoleViews[i].setTextColor(if (selected) neonGreen else textSecondary)
        }

        val target = getOrCreateWebView(index)
        for (i in webViews.indices) {
            webViews[i]?.visibility = if (i == index) View.VISIBLE else View.GONE
        }
        if (target.url.isNullOrEmpty()) {
            target.loadUrl(tab.url)
        }
    }

    private fun currentWebView(): WebView? = webViews.getOrNull(activeIndex)

    @SuppressLint("SetJavaScriptEnabled")
    private fun getOrCreateWebView(index: Int): WebView {
        webViews[index]?.let { return it }

        val wv = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(bgCarbon)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                allowFileAccess = true
                javaScriptCanOpenWindowsAutomatically = true
                setSupportMultipleWindows(false)
                useWideViewPort = true
                loadWithOverviewMode = true
                builtInZoomControls = true
                displayZoomControls = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                userAgentString = chromeUserAgent
            }

            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(this@apply, true)
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val uri = request?.url ?: return false
                    val scheme = uri.scheme?.lowercase() ?: ""
                    if (scheme == "http" || scheme == "https") {
                        return false
                    }
                    return try {
                        startActivity(Intent(Intent.ACTION_VIEW, uri))
                        true
                    } catch (_: Exception) {
                        true
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    if (view === currentWebView()) {
                        if (newProgress in 1..99) {
                            progressBar.visibility = View.VISIBLE
                            progressBar.progress = newProgress
                        } else {
                            progressBar.visibility = View.GONE
                        }
                    }
                }

                override fun onShowFileChooser(
                    webView: WebView?,
                    callback: ValueCallback<Array<Uri>>?,
                    params: FileChooserParams?
                ): Boolean {
                    filePathCallback?.onReceiveValue(null)
                    filePathCallback = callback
                    return try {
                        val intent = params?.createIntent()
                            ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                                addCategory(Intent.CATEGORY_OPENABLE)
                                type = "*/*"
                            }
                        fileChooserLauncher.launch(intent)
                        true
                    } catch (_: Exception) {
                        filePathCallback = null
                        false
                    }
                }
            }
        }

        webContainer.addView(wv)
        webViews[index] = wv
        return wv
    }

    private fun toggleGuide(show: Boolean) {
        guideOverlay.visibility = if (show) View.VISIBLE else View.GONE
    }

    private fun buildGuideOverlay(): FrameLayout {
        val overlay = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#EE070B0D"))
            isClickable = true
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(dp(16), dp(16), dp(16), dp(24))
        }

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(12))
        }
        val h1 = TextView(this).apply {
            text = "Памятка: какая нейросеть для чего"
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeBtn = makeActionBtn("✕", highlight = true) { toggleGuide(false) }
        topRow.addView(h1)
        topRow.addView(closeBtn)
        col.addView(topRow)

        tabs.forEachIndexed { idx, tab ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    setColor(bgSurface)
                    setStroke(dp(1), borderColor)
                    cornerRadius = dp(14).toFloat()
                }
                setPadding(dp(14), dp(12), dp(14), dp(12))
                val lp = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                lp.bottomMargin = dp(10)
                layoutParams = lp
                setOnClickListener {
                    toggleGuide(false)
                    selectTab(idx)
                }
            }
            val tTitle = TextView(this).apply {
                text = "${tab.title} — ${tab.shortRole}"
                setTextColor(neonGreen)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                typeface = Typeface.DEFAULT_BOLD
            }
            val tDesc = TextView(this).apply {
                text = tab.description
                setTextColor(textSecondary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setPadding(0, dp(4), 0, 0)
            }
            card.addView(tTitle)
            card.addView(tDesc)
            col.addView(card)
        }

        val siteBtn = TextView(this).apply {
            text = "Открыть живой сайт ССО «Авангард» →"
            setTextColor(bgCarbon)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(neonGreen)
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setOnClickListener {
                toggleGuide(false)
                currentWebView()?.loadUrl("https://avanpost-fab.onrender.com")
            }
        }
        col.addView(siteBtn)

        val rulesNote = TextView(this).apply {
            text = "Советы:\n• Всегда читай AGENTS.md в репо, перед тем как дать большую задачу.\n• Если код правился в Жюле/Copilot, нажми ⌂ во вкладке «Болт», чтобы подтянуть свежую ветку main.\n• Если после правки сборка упала — во вкладке «Рендер» жми Rollback на прошлый зелёный деплой."
            setTextColor(textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, dp(12), 0, 0)
        }
        col.addView(rulesNote)

        scroll.addView(col)
        overlay.addView(scroll)
        return overlay
    }

    private fun makeActionBtn(label: String, highlight: Boolean = false, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(if (highlight) neonGreen else textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(bgElevated)
                setStroke(dp(1), borderColor)
                cornerRadius = dp(10).toFloat()
            }
            val lp = LinearLayout.LayoutParams(dp(34), dp(32))
            lp.marginStart = dp(6)
            layoutParams = lp
            setOnClickListener { onClick() }
        }
    }

    private fun makeDivider(): View = View(this).apply {
        setBackgroundColor(borderColor)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()

    override fun onPause() {
        super.onPause()
        CookieManager.getInstance().flush()
    }

    override fun onDestroy() {
        webViews.forEach { it?.destroy() }
        super.onDestroy()
    }
}
