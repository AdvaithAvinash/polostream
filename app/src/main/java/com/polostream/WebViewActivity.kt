package com.polostream

import android.annotation.SuppressLint
import android.net.http.SslError
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.webkit.*
import androidx.appcompat.app.AppCompatActivity
import com.polostream.databinding.ActivityWebViewBinding

class WebViewActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_URL = "url"
        const val EXTRA_TITLE = "title"
        const val EXTRA_CLEANER_UI = "cleaner_ui"

        // Pretend to be Chrome on Android so Netflix / YouTube serve full content
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0.6099.210 Mobile Safari/537.36"

        // CSS injected when Cleaner UI is on: larger targets, hides ads, trims margins
        private val CLEANER_UI_CSS = """
            /* PoloStream cleaner-UI injection */
            .ad-container, #masthead-ad, ytd-display-ad-renderer,
            ytd-banner-promo-renderer, ytd-statement-banner-renderer,
            .ytp-ad-module, [class*="ad-"], [id*="ad-"] { display:none!important; }

            body { font-size:18px!important; margin:0!important; padding:0!important; }

            button, a, [role="button"], .yt-icon-button {
                min-height:52px!important;
                min-width:52px!important;
            }

            h1, h2, h3, .ytd-video-primary-info-renderer h1 {
                font-size:20px!important;
                line-height:1.3!important;
            }

            /* Netflix — hide nav noise */
            .pinning-header, .nfHeader { display:none!important; }
        """.trimIndent()
    }

    private lateinit var binding: ActivityWebViewBinding

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        binding = ActivityWebViewBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val url = intent.getStringExtra(EXTRA_URL) ?: "https://m.youtube.com"
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "PoloStream"
        val cleanerUi = intent.getBooleanExtra(EXTRA_CLEANER_UI, false)

        supportActionBar?.title = title

        configureWebView(url, cleanerUi)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView(url: String, cleanerUi: Boolean) {
        with(binding.webView) {
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                allowFileAccess = true
                allowContentAccess = true
                mediaPlaybackRequiresUserGesture = false
                @Suppress("DEPRECATION")
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                useWideViewPort = true
                loadWithOverviewMode = !cleanerUi
                setSupportZoom(!cleanerUi)
                builtInZoomControls = !cleanerUi
                displayZoomControls = false
                userAgentString = USER_AGENT
                cacheMode = WebSettings.LOAD_DEFAULT
                javaScriptCanOpenWindowsAutomatically = true
            }

            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(this@with, true)
            }

            webChromeClient = object : WebChromeClient() {
                override fun onPermissionRequest(request: PermissionRequest?) {
                    // Grant all media/DRM permissions the page requests
                    request?.grant(request.resources)
                }

                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    binding.fullscreenContainer.addView(view)
                    binding.fullscreenContainer.visibility = View.VISIBLE
                    binding.webView.visibility = View.GONE
                }

                override fun onHideCustomView() {
                    binding.fullscreenContainer.removeAllViews()
                    binding.fullscreenContainer.visibility = View.GONE
                    binding.webView.visibility = View.VISIBLE
                }
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ) = false   // stay inside WebView for all navigation

                @Suppress("OVERRIDE_DEPRECATION")
                override fun onReceivedSslError(
                    view: WebView?,
                    handler: SslErrorHandler?,
                    error: SslError?
                ) {
                    handler?.proceed()
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    if (cleanerUi) injectCleanerUi()
                }
            }

            loadUrl(url)
        }
    }

    private fun injectCleanerUi() {
        val css = CLEANER_UI_CSS.replace("`", "\\`")
        binding.webView.evaluateJavascript(
            """
            (function(){
                var s = document.createElement('style');
                s.type = 'text/css';
                s.innerHTML = `$css`;
                document.head.appendChild(s);
            })();
            """.trimIndent(),
            null
        )
    }

    @Deprecated("Deprecated in API 33")
    override fun onBackPressed() {
        if (binding.webView.canGoBack()) binding.webView.goBack()
        else @Suppress("DEPRECATION") super.onBackPressed()
    }

    override fun onPause() { super.onPause(); binding.webView.onPause() }
    override fun onResume() { super.onResume(); binding.webView.onResume() }
    override fun onDestroy() { binding.webView.destroy(); super.onDestroy() }
}
