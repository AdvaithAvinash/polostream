package com.polostream.streaming

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.Surface
import android.webkit.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Manages a WebView that runs on the main thread and is rendered onto
 * an android.view.Surface (supplied by the Android Auto host) at ~30 fps
 * on a dedicated background thread.
 *
 * Rendering pipeline:
 *   render thread  → post "draw webview" to main thread → lock surface canvas
 *                  → drawBitmap → unlockAndPost
 *
 * Touch events arrive from the car's SurfaceCallback and are dispatched
 * back to the WebView as MotionEvents on the main thread.
 */
class WebViewRenderer(
    private val context: Context,
    private val url: String
) {

    companion object {
        // Pretend to be Chrome so streaming sites serve the full experience
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0.6099.210 Mobile Safari/537.36"

        private const val FRAME_INTERVAL_MS = 33L   // ~30 fps
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var renderThread: HandlerThread? = null
    private var renderHandler: Handler? = null

    private var webView: WebView? = null
    private var surface: Surface? = null
    private var surfaceWidth = 1280
    private var surfaceHeight = 720
    private var rendering = false

    // ── Initialise ────────────────────────────────────────────────────────────

    @SuppressLint("SetJavaScriptEnabled")
    fun initialize() {
        mainHandler.post { createWebView() }

        renderThread = HandlerThread("PoloStream-Render").apply { start() }
        renderHandler = Handler(renderThread!!.looper)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView() {
        webView = WebView(context).apply {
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
                loadWithOverviewMode = true
                userAgentString = USER_AGENT
                cacheMode = WebSettings.LOAD_DEFAULT
                setSupportZoom(true)
                builtInZoomControls = false
                displayZoomControls = false
            }

            webChromeClient = object : WebChromeClient() {
                override fun onPermissionRequest(request: PermissionRequest?) {
                    // Grant every permission the page asks for (DRM, mic, camera)
                    mainHandler.post { request?.grant(request.resources) }
                }
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ) = false   // stay in the WebView

                @Suppress("OVERRIDE_DEPRECATION")
                override fun onReceivedSslError(
                    view: WebView?,
                    handler: SslErrorHandler?,
                    error: android.net.http.SslError?
                ) {
                    handler?.proceed()
                }
            }

            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(this@apply, true)
            }

            // Size the WebView to match the car screen before first load
            layout(0, 0, surfaceWidth, surfaceHeight)
            loadUrl(url)
        }
    }

    // ── Surface lifecycle ─────────────────────────────────────────────────────

    fun attachToSurface(surface: Surface?, width: Int, height: Int) {
        this.surface = surface
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)

        mainHandler.post {
            webView?.layout(0, 0, surfaceWidth, surfaceHeight)
        }

        if (!rendering) {
            rendering = true
            scheduleNextFrame()
        }
    }

    fun onVisibleAreaChanged(rect: Rect) {
        // The visible (non-occluded) rect; resize if it differs significantly
        if (rect.width() > 0 && rect.height() > 0) {
            mainHandler.post {
                webView?.layout(rect.left, rect.top, rect.right, rect.bottom)
            }
        }
    }

    fun detachFromSurface() {
        rendering = false
        surface = null
        renderHandler?.removeCallbacksAndMessages(null)
    }

    // ── Render loop ───────────────────────────────────────────────────────────

    private fun scheduleNextFrame() {
        renderHandler?.postDelayed({
            if (rendering) {
                renderFrame()
                scheduleNextFrame()
            }
        }, FRAME_INTERVAL_MS)
    }

    private fun renderFrame() {
        val s = surface?.takeIf { it.isValid } ?: return

        val bmp = Bitmap.createBitmap(surfaceWidth, surfaceHeight, Bitmap.Config.ARGB_8888)
        val latch = CountDownLatch(1)

        mainHandler.post {
            try {
                val canvas = Canvas(bmp)
                canvas.drawColor(Color.BLACK)
                webView?.draw(canvas)
            } finally {
                latch.countDown()
            }
        }

        // Wait at most half a frame for the draw to finish
        if (!latch.await(FRAME_INTERVAL_MS / 2, TimeUnit.MILLISECONDS)) {
            bmp.recycle()
            return
        }

        try {
            val canvas = s.lockCanvas(null) ?: return
            canvas.drawBitmap(bmp, 0f, 0f, null)
            s.unlockCanvasAndPost(canvas)
        } catch (_: Exception) {
            // Surface was invalidated between the isValid check and lockCanvas
        } finally {
            bmp.recycle()
        }
    }

    // ── Touch forwarding ──────────────────────────────────────────────────────

    fun sendClick(x: Float, y: Float) {
        val t = SystemClock.uptimeMillis()
        dispatch(MotionEvent.obtain(t, t,      MotionEvent.ACTION_DOWN, x, y, 0))
        dispatch(MotionEvent.obtain(t, t + 80, MotionEvent.ACTION_UP,   x, y, 0))
    }

    fun sendScroll(x: Float, y: Float, distanceX: Float, distanceY: Float) {
        val t = SystemClock.uptimeMillis()
        dispatch(MotionEvent.obtain(t, t, MotionEvent.ACTION_MOVE, x - distanceX, y - distanceY, 0))
    }

    fun sendFling(velocityX: Float, velocityY: Float) {
        mainHandler.post { webView?.flingScroll(velocityX.toInt(), velocityY.toInt()) }
    }

    private fun dispatch(event: MotionEvent) {
        mainHandler.post {
            webView?.dispatchTouchEvent(event)
            event.recycle()
        }
    }

    // ── Misc controls ─────────────────────────────────────────────────────────

    fun reload() {
        mainHandler.post { webView?.reload() }
    }

    fun destroy() {
        rendering = false
        renderHandler?.removeCallbacksAndMessages(null)
        renderThread?.quitSafely()
        mainHandler.post {
            webView?.stopLoading()
            webView?.destroy()
            webView = null
        }
    }
}
