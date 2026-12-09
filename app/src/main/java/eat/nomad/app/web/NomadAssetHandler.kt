package eat.nomad.app.web

import android.content.Context
import android.webkit.MimeTypeMap
import android.webkit.WebResourceResponse
import androidx.webkit.WebViewAssetLoader
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream

/**
 * Serves the built Lovable frontend (assets/web) and scanned menu photos
 * (filesDir/scans) on https://appassets.androidplatform.net — a secure origin,
 * so module scripts, localStorage and getUserMedia all behave like the web.
 */
class NomadAssetHandler(private val context: Context) : WebViewAssetLoader.PathHandler {

    private val webDir = "web"
    private val scansDir = File(context.filesDir, "scans")

    override fun handle(path: String): WebResourceResponse? {
        // "/" and "/index.html" -> the SPA shell.
        val clean = path.removePrefix("/").trim('/')
        if (clean.isEmpty() || clean == "index.html") return asset("index.html")

        // Scanned menu photos live on the filesystem, not in assets.
        if (clean.startsWith("scans/")) return scanFile(clean.removePrefix("scans/"))

        // aapt2 drops "__"-prefixed asset dirs, so the bundled Lovable images
        // are installed as l5e-assets/ and served at their original /__l5e/ URLs.
        if (clean.startsWith("__l5e/")) return asset("l5e-assets/" + clean.removePrefix("__l5e/"))

        return asset(clean)
    }

    private fun asset(path: String): WebResourceResponse? = runCatching {
        val bytes = context.assets.open("$webDir/$path").use { it.readBytes() }
        response(path, bytes.size.toLong()) { ByteArrayInputStream(bytes) }
    }.getOrNull()

    private fun scanFile(name: String): WebResourceResponse? {
        // The name comes from our own MenuDef JSON, but never trust a path.
        if (!Regex("[A-Za-z0-9._-]+").matches(name) || name.contains("..")) return null
        val file = File(scansDir, name)
        if (!file.exists()) return null
        return response(name, file.length()) { FileInputStream(file) }
    }

    private fun response(name: String, length: Long, open: () -> InputStream): WebResourceResponse =
        WebResourceResponse(mimeFor(name), null, open())

    private fun mimeFor(name: String): String = when (val ext = name.substringAfterLast('.', "").lowercase()) {
        "html" -> "text/html"
        "js", "mjs" -> "text/javascript"
        "css" -> "text/css"
        "json", "webmanifest" -> "application/json"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "svg" -> "image/svg+xml"
        "ico" -> "image/x-icon"
        "woff2" -> "font/woff2"
        "woff" -> "font/woff"
        "ttf" -> "font/ttf"
        "txt" -> "text/plain"
        else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }
}
