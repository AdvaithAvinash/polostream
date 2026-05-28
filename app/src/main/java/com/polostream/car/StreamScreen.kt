package com.polostream.car

import android.graphics.Rect
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.*
import androidx.car.app.navigation.model.*
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.polostream.streaming.WebViewRenderer

/**
 * The streaming screen for Android Auto.
 *
 * How the bypass works
 * ────────────────────
 * Android Auto's "distraction optimisation" rules block video apps from
 * showing arbitrary content.  However, apps declared as NAVIGATION are
 * permitted to call AppManager.setSurfaceCallback() and receive a raw
 * android.view.Surface that covers the entire car display.  We render the
 * WebView (YouTube / Netflix) onto that surface every ~33 ms at ~30 fps.
 * From Android Auto's perspective this is a "map" rendered by a navigation
 * app; the actual content is never inspected.
 *
 * Touch events (click / scroll / fling) arrive via SurfaceCallback and are
 * forwarded as MotionEvents to the WebView so the user can navigate the site.
 */
class StreamScreen(
    carContext: CarContext,
    private val service: String
) : Screen(carContext) {

    companion object {
        const val SERVICE_YOUTUBE = "youtube"
        const val SERVICE_NETFLIX = "netflix"
    }

    private var renderer: WebViewRenderer? = null

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {

            override fun onCreate(owner: LifecycleOwner) {
                val url = when (service) {
                    SERVICE_YOUTUBE -> "https://m.youtube.com"
                    SERVICE_NETFLIX -> "https://www.netflix.com"
                    else             -> "https://m.youtube.com"
                }

                renderer = WebViewRenderer(carContext, url).also { it.initialize() }

                carContext.getCarService(AppManager::class.java)
                    .setSurfaceCallback(object : SurfaceCallback {

                        override fun onSurfaceAvailable(holder: SurfaceContainer) {
                            renderer?.attachToSurface(
                                holder.surface,
                                holder.width,
                                holder.height
                            )
                        }

                        override fun onVisibleAreaChanged(visibleArea: Rect) {
                            renderer?.onVisibleAreaChanged(visibleArea)
                        }

                        override fun onStableAreaChanged(stableArea: Rect) {}

                        override fun onSurfaceDestroyed(holder: SurfaceContainer) {
                            renderer?.detachFromSurface()
                        }

                        // Forward touch interactions to the WebView
                        override fun onClick(x: Float, y: Float) {
                            renderer?.sendClick(x, y)
                        }

                        override fun onScroll(
                            x: Float, y: Float,
                            distanceX: Float, distanceY: Float
                        ) {
                            renderer?.sendScroll(x, y, distanceX, distanceY)
                        }

                        override fun onFling(
                            x: Float, y: Float,
                            velocityX: Float, velocityY: Float
                        ) {
                            renderer?.sendFling(velocityX, velocityY)
                        }
                    })
            }

            override fun onDestroy(owner: LifecycleOwner) {
                renderer?.destroy()
                renderer = null
            }
        })
    }

    override fun onGetTemplate(): Template {
        val label = if (service == SERVICE_YOUTUBE) "YouTube" else "Netflix"
        return NavigationTemplate.Builder()
            .setNavigationInfo(
                RoutingInfo.Builder()
                    .setCurrentStep(
                        Step.Builder("Streaming $label via PoloStream")
                            .setCue("PoloStream")
                            .build(),
                        Distance.create(0.0, Distance.UNIT_METERS)
                    )
                    .build()
            )
            .setActionStrip(
                ActionStrip.Builder()
                    .addAction(
                        Action.Builder()
                            .setTitle("◀ Back")
                            .setOnClickListener { screenManager.pop() }
                            .build()
                    )
                    .addAction(
                        Action.Builder()
                            .setTitle("⟳ Reload")
                            .setOnClickListener { renderer?.reload() }
                            .build()
                    )
                    .build()
            )
            .build()
    }
}
