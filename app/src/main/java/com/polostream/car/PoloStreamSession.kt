package com.polostream.car

import android.content.Intent
import androidx.car.app.Screen
import androidx.car.app.Session

class PoloStreamSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen = HomeScreen(carContext)
}
