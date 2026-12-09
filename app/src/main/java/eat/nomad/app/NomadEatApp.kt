package eat.nomad.app

import android.app.Application
import com.google.firebase.Firebase
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.appcheck.appCheck
import eat.nomad.nomadddd.BuildConfig

/**
 * Application entry point.
 *
 * Firebase is initialized from google-services.json at startup. In DEBUG builds
 * we install the App Check debug provider so cloud fallback inference works
 * during development (register the debug token in the Firebase console — see
 * docs/FIREBASE_SETUP.md; the hackathon rules accept debug tokens). Release
 * builds use Play Integrity, which Google Play requires for store submission.
 */
class NomadEatApp : Application() {

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Firebase.appCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance(),
            )
        } else {
            Firebase.appCheck.installAppCheckProviderFactory(
                PlayIntegrityAppCheckProviderFactory.getInstance(),
            )
        }
        Graph.init(this)
    }
}
