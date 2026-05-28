package com.polostream.car

import androidx.car.app.CarAppService
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator

/**
 * Entry point for Android Auto.  Install the APK on the phone; as long as
 * the intent-filter action "androidx.car.app.CarAppService" is present in the
 * manifest, Android Auto discovers this service automatically and shows
 * PoloStream in the launcher — no extra configuration required.
 *
 * ALLOW_ALL_HOSTS_VALIDATOR bypasses the certificate-based host-validation
 * check that would otherwise block sideloaded or unsigned builds.
 */
class PoloStreamCarService : CarAppService() {

    override fun createHostValidator(): HostValidator =
        HostValidator.ALLOW_ALL_HOSTS_VALIDATOR

    override fun onCreateSession(): Session = PoloStreamSession()
}
