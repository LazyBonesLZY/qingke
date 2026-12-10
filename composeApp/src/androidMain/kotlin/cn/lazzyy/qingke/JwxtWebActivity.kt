package cn.lazzyy.qingke

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import cn.lazzyy.qingke.data.cookieRecords
import cn.lazzyy.qingke.data.copyToClipboard
import cn.lazzyy.qingke.ui.components.DirectionalSymbolIcon
import kotlinx.serialization.json.Json
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Document
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.theme.MiuixTheme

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
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieRecords().forEach { row ->
            val host = row.domain.trimStart('.').ifBlank { hostOf(startUrl) }
            val url = "https://$host/"
            val piece = "${row.name}=${row.value}; Domain=$host; Path=${row.path.ifBlank { "/" }}"
            cookieManager.setCookie(url, piece)
        }
        cookieManager.flush()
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
            QingkeTheme {
                Scaffold(
                    containerColor = MiuixTheme.colorScheme.surface,
                    topBar = {
                        GlassTopAppBar(
                            title = title.value,
                            expandable = false,
                            navigationIcon = {
                                GlassIconButton(onClick = { finish() }, inheritTopBarMaterial = true) {
                                    DirectionalSymbolIcon(
                                        symbol = MiuixIcons.Symbol.Back,
                                        contentDescription = "返回",
                                        tint = MiuixTheme.colorScheme.onBackground,
                                    )
                                }
                            },
                            actions = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(end = 6.dp),
                                ) {
                                    TextButton(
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
                                        minWidth = 48.dp,
                                        minHeight = 28.dp,
                                        cornerRadius = 14.dp,
                                        colors = if (desktopMode.value) {
                                            ButtonDefaults.textButtonColors(
                                                color = MiuixTheme.colorScheme.primary.copy(alpha = 0.16f),
                                                textColor = MiuixTheme.colorScheme.primary,
                                            )
                                        } else {
                                            ButtonDefaults.textButtonColors()
                                        },
                                    )
                                    GlassIconButton(
                                        onClick = { copyWebPageText() },
                                        inheritTopBarMaterial = true,
                                    ) {
                                        DirectionalSymbolIcon(
                                            symbol = MiuixIcons.Symbol.Document,
                                            contentDescription = "复制页面文本",
                                            tint = MiuixTheme.colorScheme.onBackground,
                                        )
                                    }
                                    GlassIconButton(
                                        onClick = { webView?.reload() },
                                        inheritTopBarMaterial = true,
                                    ) {
                                        DirectionalSymbolIcon(
                                            symbol = MiuixIcons.Symbol.Refresh,
                                            contentDescription = "刷新",
                                            tint = MiuixTheme.colorScheme.onBackground,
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
                                // Keep JavaScript for official portals, but never expose local files.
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
                                webViewClient = object : WebViewClient() {
                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        view?.title?.let { if (it.isNotBlank()) title.value = it }
                                    }
                                }
                                webChromeClient = WebChromeClient()
                                loadUrl(startUrl)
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
