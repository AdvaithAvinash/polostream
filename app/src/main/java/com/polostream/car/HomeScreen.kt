package com.polostream.car

import android.graphics.Color
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.*
import androidx.core.graphics.drawable.IconCompat

/**
 * First screen the user sees when opening PoloStream in Android Auto.
 *
 * Flow:
 *  1. Safety warning (dismissible) — shown once per session.
 *  2. Home grid — YouTube / Netflix tiles.
 *  3. Tapping a tile pushes StreamScreen, which takes over the car surface
 *     and begins projecting the WebView.
 */
class HomeScreen(carContext: CarContext) : Screen(carContext) {

    private var warningDismissed = false

    override fun onGetTemplate(): Template =
        if (!warningDismissed) buildWarningTemplate() else buildHomeGrid()

    // ── Safety warning ────────────────────────────────────────────────────────

    private fun buildWarningTemplate(): Template =
        MessageTemplate.Builder(
            "⚠️  Safety Warning\n\n" +
            "PoloStream streams YouTube and Netflix video directly onto the car screen.\n\n" +
            "Kindly do not use this while driving. " +
            "Watching video while driving is extremely dangerous and may be illegal " +
            "in your jurisdiction. The developers accept no liability for any accident " +
            "or legal penalty arising from use while driving.\n\n" +
            "By continuing you confirm you are a passenger, or the vehicle is stationary."
        )
            .setTitle("PoloStream")
            .setHeaderAction(Action.APP_ICON)
            .addAction(
                Action.Builder()
                    .setTitle("I Understand – Continue")
                    .setBackgroundColor(CarColor.createCustom(Color.RED, Color.RED))
                    .setOnClickListener {
                        warningDismissed = true
                        invalidate()
                    }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("Exit")
                    .setOnClickListener { carContext.finishCarApp() }
                    .build()
            )
            .build()

    // ── Home grid ─────────────────────────────────────────────────────────────

    private fun buildHomeGrid(): Template =
        GridTemplate.Builder()
            .setTitle("PoloStream")
            .setHeaderAction(Action.APP_ICON)
            .setSingleList(
                ItemList.Builder()
                    .addItem(gridItem("YouTube",  "Stream YouTube",  StreamScreen.SERVICE_YOUTUBE))
                    .addItem(gridItem("Netflix",  "Stream Netflix",  StreamScreen.SERVICE_NETFLIX))
                    .build()
            )
            .build()

    private fun gridItem(title: String, subtitle: String, service: String): GridItem =
        GridItem.Builder()
            .setTitle(title)
            .setText(subtitle)
            .setImage(
                CarIcon.Builder(
                    IconCompat.createWithResource(carContext, android.R.drawable.ic_media_play)
                ).build()
            )
            .setOnClickListener {
                screenManager.push(StreamScreen(carContext, service))
            }
            .build()
}
