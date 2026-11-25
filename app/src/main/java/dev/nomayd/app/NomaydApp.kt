package dev.nomayd.app

import android.app.Application
import com.google.firebase.Firebase
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.appCheck

/**
 * Application entry point.
 *
 * Firebase is initialized from google-services.json at startup. In DEBUG builds
 * we install the App Check debug provider so cloud fallback inference works
 * during development (register the debug token in the Firebase console — see
 * docs/FIREBASE_SETUP.md). For release, swap in Play Integrity.
 */
class NomaydApp : Application() {

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Firebase.appCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
        }
        Graph.init(this)
    }
}
