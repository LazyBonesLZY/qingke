package cn.lazzyy.qingke

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import cn.lazzyy.qingke.data.AppRepository
import cn.lazzyy.qingke.data.cookieRecords
import cn.lazzyy.qingke.data.copyToClipboard
import cn.lazzyy.qingke.data.ignoreRequestFailure
import cn.lazzyy.qingke.ui.adaptive.QingkeAdaptiveTheme
import cn.lazzyy.qingke.ui.adaptive.QingkeIconButton
import cn.lazzyy.qingke.ui.adaptive.QingkeTextButton
import cn.lazzyy.qingke.ui.adaptive.QingkeTopBar
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import kotlinx.serialization.json.Json
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Document
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.LocalContentColor

class JwxtWebActivity : ComponentActivity() {
    private var webView: WebView? = null

    override fun onDestroy() {
        webView?.apply {
            stopLoading()
            destroy()
        }
        webView = null
        super.onDestroy()
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val startUrl = intent.getStringExtra(EXTRA_URL) ?: "https://jwxt.gzus.edu.cn/jwglxt/xtgl/login_slogin.html"
        val title = mutableStateOf(intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { titleFor(startUrl) })
        val desktopMode = mutableStateOf(false)
        val initialSnap = AppRepository.shared.state.value
        val accountKey = "${initialSnap.settings.schoolId}:${initialSnap.session.studentId}:${initialSnap.session.loggedIn}"
        val accountChanged = lastAccountKey != null && lastAccountKey != accountKey
        lastAccountKey = accountKey
        if (accountChanged || !initialSnap.session.loggedIn) {
            ignoreRequestFailure { WebStorage.getInstance().deleteAllData() }
        }
        // 进入 WebView 前先清空历史 Cookie，待异步清理完成后再只注入当前账号的有效 Cookie 并加载目标页，
        // 彻底杜绝切换账号或退登后的旧账号 Cookie 串号残留。
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        val records = cookieRecords()
        var cookiesReady = false
        var pendingLoad = false
        cookieManager.removeAllCookies {
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                records.forEach { row ->
                    val host = row.domain.trimStart('.').ifBlank { hostOf(startUrl) }
                    val url = "https://$host/"
                    val piece = "${row.name}=${row.value}; Domain=$host; Path=${row.path.ifBlank { "/" }}"
                    cookieManager.setCookie(url, piece)
                }
                cookieManager.flush()
                cookiesReady = true
                if (pendingLoad) {
                    pendingLoad = false
                    webView?.loadUrl(startUrl)
                }
            }
        }
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    val view = webView
                    if (view != null && view.canGoBack()) view.goBack() else finish()
                }
            },
        )
        setContent {
            val snapshot by AppRepository.shared.state.collectAsState()
            QingkeTheme(settings = snapshot.settings) {
                Scaffold(
                    containerColor = LocalQingkeOpaqueSurface.current,
                    topBar = {
                        QingkeTopBar(
                            title = title.value,
                            onBack = { finish() },
                            actions = {
                                val isMiuix = QingkeAdaptiveTheme.mode == QingkeUiMode.Miuix
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = if (isMiuix) Modifier.padding(end = 6.dp) else Modifier,
                                ) {
                                    QingkeTextButton(
                                        text = if (desktopMode.value) "电脑版" else "手机版",
                                        onClick = {
                                            val next = !desktopMode.value
                                            desktopMode.value = next
                                            webView?.apply {
                                                settings.userAgentString = if (next) DESKTOP_UA else MOBILE_UA
                                                settings.useWideViewPort = true
                                                settings.loadWithOverviewMode = true
                                                reload()
                                            }
                                        },
                                        primary = desktopMode.value,
                                        minHeight = 30.dp,
                                        insideMargin = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                    QingkeIconButton(
                                        onClick = { copyWebPageText() },
                                        tonalChrome = true,
                                        minSize = 34.dp,
                                    ) {
                                        Icon(
                                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Document),
                                            contentDescription = "复制页面文本",
                                            tint = LocalContentColor.current,
                                        )
                                    }
                                    QingkeIconButton(
                                        onClick = { webView?.reload() },
                                        tonalChrome = true,
                                        minSize = 34.dp,
                                    ) {
                                        Icon(
                                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Refresh),
                                            contentDescription = "刷新",
                                            tint = LocalContentColor.current,
                                        )
                                    }
                                }
                            },
                        )
                    },
                ) { padding ->
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                webView = this
                                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                settings.javaScriptEnabled = true
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                @Suppress("DEPRECATION")
                                settings.allowFileAccessFromFileURLs = false
                                @Suppress("DEPRECATION")
                                settings.allowUniversalAccessFromFileURLs = false
                                settings.domStorageEnabled = true
                                settings.useWideViewPort = true
                                settings.loadWithOverviewMode = true
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                settings.userAgentString = MOBILE_UA
                                if (accountChanged || !initialSnap.session.loggedIn) {
                                    clearCache(true)
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        view?.title?.let { if (it.isNotBlank()) title.value = it }
                                    }
                                }
                                webChromeClient = WebChromeClient()
                                if (cookiesReady) {
                                    loadUrl(startUrl)
                                } else {
                                    pendingLoad = true
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize().padding(padding),
                    )
                }
            }
        }
    }

    private fun copyWebPageText() {
        val view = webView ?: return
        view.evaluateJavascript(
            "(function(){try{return document.body ? document.body.innerText : '';}catch(e){return '';}})()",
        ) { raw ->
            val decoded = runCatching { Json.decodeFromString<String>(raw ?: "\"\"") }
                .getOrDefault("")
                .trim()
            if (decoded.isBlank()) {
                Toast.makeText(this, "当前页面没有可复制的文本", Toast.LENGTH_SHORT).show()
            } else {
                copyToClipboard(decoded)
                Toast.makeText(this, "已复制页面文本，可发给 AI 整理后导入课表", Toast.LENGTH_SHORT).show()
            }
        }
    }

    companion object {
        const val EXTRA_URL = "url"
        const val EXTRA_TITLE = "title"
        @Volatile
        private var lastAccountKey: String? = null
        private const val MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 15; Qingke) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36"
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"
    }
}

private fun titleFor(url: String): String = when {
    url.contains("ecarduser.gzus.edu.cn") -> "一卡通"
    url.contains("ehall.gzus.edu.cn") -> "办事大厅"
    url.contains("cas.gzus.edu.cn") || url.contains("sso.gzus.edu.cn") -> "统一身份认证"
    else -> "教务网页"
}

private fun hostOf(url: String): String =
    url.substringAfter("://").substringBefore("/").substringBefore(":")
