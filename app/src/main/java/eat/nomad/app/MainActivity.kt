package eat.nomad.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.util.Log
import android.view.ViewGroup
import android.widget.FrameLayout
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import eat.nomad.app.visual.OverlayView
import eat.nomad.app.web.NomadAssetHandler
import eat.nomad.app.web.NomadBridge

/**
 * The app shell: a WebView hosting the Lovable frontend, byte-for-byte, with
 * the native capabilities (camera OCR, AI decode, speech) behind the
 * `Nomad` JavaScript bridge. All UI lives in the web layer; this class only
 * wires the platform seams (permissions, file picker, asset serving).
 */
class MainActivity : ComponentActivity() {

    private lateinit var webView: WebView
    private lateinit var overlayView: OverlayView
    private lateinit var bridge: NomadBridge

    private var pendingCameraGrant: PermissionRequest? = null
    private var pendingFileChooser: ValueCallback<Array<Uri>>? = null
    private var micPermissionCallback: ((Boolean) -> Unit)? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private val cameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val request = pendingCameraGrant
            pendingCameraGrant = null
            if (granted) request?.grant(request.resources) else request?.deny()
        }

    private val micPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            micPermissionCallback?.invoke(granted)
            micPermissionCallback = null
        }

    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result: ActivityResult ->
            val callback = pendingFileChooser
            pendingFileChooser = null
            callback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data))
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        bridge = NomadBridge(this)

        webView = WebView(this)
        webView.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        webView.setBackgroundColor(0xFFFBF8F2.toInt()) // the Paris cream, no white flash
        if (BuildConfig.DEBUG) WebView.setWebContentsDebuggingEnabled(true)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
            allowContentAccess = false
            cacheMode = WebSettings.LOAD_DEFAULT
            useWideViewPort = true
            loadWithOverviewMode = true
        }

        val assetLoader = WebViewAssetLoader.Builder()
            .setDomain(ASSET_DOMAIN)
            .addPathHandler("/", NomadAssetHandler(this))
            .build()

        val shim = runCatching { assets.open("web-shim.js").bufferedReader().use { it.readText() } }.getOrNull().orEmpty()
        // Modern WebView runs this before any page script; older builds inject on page start instead.
        val documentStartSupported = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
        Log.i("NomadWeb", "shim bytes=${shim.length} documentStart=$documentStartSupported")
        var shimChecked = false
        if (documentStartSupported && shim.isNotEmpty()) {
            WebViewCompat.addDocumentStartJavaScript(webView, shim, setOf("https://$ASSET_DOMAIN"))
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                assetLoader.shouldInterceptRequest(request.url)

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (request.url.host == ASSET_DOMAIN) return false // our own origin
                // Anything off-origin (links shared into the journal, etc.) opens outside the app.
                return try {
                    startActivity(Intent(Intent.ACTION_VIEW, request.url))
                    true
                } catch (e: Exception) {
                    true
                }
            }

            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                if (!documentStartSupported && shim.isNotEmpty()) view.evaluateJavascript(shim, null)
            }

            override fun onPageFinished(view: WebView, url: String) {
                if (!shimChecked) {
                    shimChecked = true
                    view.evaluateJavascript("console.log('[nomad] shim hook=' + (typeof window.__nomadDecode) + ' bridge=' + (typeof window.Nomad));", null)
                }
                bridge.refreshModelStatusAsync()
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(consoleMessage: android.webkit.ConsoleMessage?): Boolean {
                if (consoleMessage != null) {
                    val level = when (consoleMessage.messageLevel()) {
                        android.webkit.ConsoleMessage.MessageLevel.TIP -> "TIP"
                        android.webkit.ConsoleMessage.MessageLevel.LOG -> "LOG"
                        android.webkit.ConsoleMessage.MessageLevel.WARNING -> "WARN"
                        android.webkit.ConsoleMessage.MessageLevel.ERROR -> "ERROR"
                        else -> "?"
                    }
                    Log.i("NomadWeb", "[$level] ${consoleMessage.message()} (${consoleMessage.sourceId()}:${consoleMessage.lineNumber()})")
                    return true
                }
                return false
            }

            override fun onPermissionRequest(request: PermissionRequest) {
                val needsCamera = request.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)
                if (!needsCamera) {
                    request.deny()
                    return
                }
                if (hasPermission(Manifest.permission.CAMERA)) {
                    request.grant(request.resources)
                } else {
                    pendingCameraGrant = request
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            }

            override fun onShowFileChooser(
                webView: WebView,
                filePathCallback: ValueCallback<Array<Uri>>,
                fileChooserParams: FileChooserParams,
            ): Boolean {
                pendingFileChooser?.onReceiveValue(null)
                pendingFileChooser = filePathCallback
                return try {
                    fileChooserLauncher.launch(fileChooserParams.createIntent())
                    true
                } catch (e: Exception) {
                    pendingFileChooser = null
                    false
                }
            }
        }

        overlayView = OverlayView(this)
        overlayView.layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)

        val frameLayout = FrameLayout(this)
        frameLayout.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        frameLayout.addView(webView)
        frameLayout.addView(overlayView)

        bridge.attach(webView, overlayView)
        webView.addJavascriptInterface(bridge, "Nomad")

        // Acquire a wakelock to prevent Samsung FrecessHandler from freezing the app
        // during OCR scans. The lock is held for the app lifetime and released in onDestroy.
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "nomad.eat:scan")
        wakeLock?.acquire()
        Log.i("NomadWeb", "wakelock acquired")

        // Keep the menu overlay in the WebView, where it shares the image's
        // crop and viewport coordinates. A full-screen native canvas scales
        // photo-pixel boxes against the entire screen and misplaces the labels.
        setContentView(frameLayout)
        webView.loadUrl("https://$ASSET_DOMAIN/")
    }

    /** The bridge asks for mic permission before native speech recognition starts. */
    fun requestMicPermission(onResult: (Boolean) -> Unit) {
        if (hasPermission(Manifest.permission.RECORD_AUDIO)) {
            onResult(true)
            return
        }
        micPermissionCallback = onResult
        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Mirror the app's own back controls; at the journal root, go home.
        webView.evaluateJavascript("window.__nomadBack&&window.__nomadBack()", null)
    }

    override fun onDestroy() {
        wakeLock?.release()
        webView.destroy()
        super.onDestroy()
    }

    private companion object {
        const val ASSET_DOMAIN = "appassets.androidplatform.net"
    }
}
