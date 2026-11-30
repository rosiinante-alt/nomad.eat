package eat.nomad.app.web

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import eat.nomad.app.BuildConfig
import eat.nomad.app.Graph
import eat.nomad.app.ai.AiSource
import eat.nomad.app.ai.DecodedMenu
import eat.nomad.app.ai.LocalMenuDecoder
import eat.nomad.app.ai.MenuNaming
import eat.nomad.app.ai.MenuPage
import eat.nomad.app.ai.PageLine
import eat.nomad.app.ai.PageWord
// The frontend's own box shape is called Box here; the OCR geometry is not.
import eat.nomad.app.ai.Box as PixelBox
import eat.nomad.app.visual.ColorSampler
import eat.nomad.app.visual.MenuAnchorer
import eat.nomad.app.ocr.OcrLine
import eat.nomad.app.ocr.OcrResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Camera frame -> the exact MenuDef JSON the Lovable frontend consumes.
 *
 * Pipeline (all on-device except the AI decode, which prefers Gemini Nano):
 *   JPEG -> downscale -> ML Kit OCR (best of 4 script recognizers)
 *        -> Firebase AI decode (dishes + sections, structured output)
 *        -> MenuAnchorer (match printed names to OCR line boxes, sample colors)
 *        -> frontend-shaped JSON, photo + manifest persisted for the journal.
 *
 * The AI never guesses coordinates: pill boxes come from OCR lines only, and
 * dishes that cannot be found on the photo are dropped (which also filters
 * hallucinated dishes).
 */
class ScanPipeline(private val context: Context) {

    // ---------------- frontend shapes (src/nomayd/data.ts + menus.ts) ----------------

    @Serializable
    data class Box(val x: Int, val y: Int, val w: Int, val h: Int)

    @Serializable
    data class Visual(val bg: String, val fg: String)

    @Serializable
    data class Variant(
        val id: String,
        val label: String,
        val localLabel: String,
        val localName: String,
        val romanized: String,
        val englishName: String,
        val priceText: String,
    )

    @Serializable
    data class Dish(
        val id: String,
        val page: Int,
        val localName: String,
        val englishName: String,
        val romanized: String,
        val priceText: String,
        val box: Box,
        /** "dish" or "heading" — absent lets the frontend decide from the text. */
        val kind: String? = null,
        val confidence: Double = 1.0,
        val allergens: List<String> = emptyList(),
        val dietaryTags: List<String> = emptyList(),
        val spiceLevel: Int = 0,
        val variants: List<Variant> = emptyList(),
        val visual: Visual? = null,
    )

    @Serializable
    data class Page(val label: String, val y0: Int, val y1: Int)

    @Serializable
    data class MenuDef(
        val id: String,
        val name: String,
        val place: String,
        val cuisine: String,
        val lang: String,
        val langPair: String,
        val image: String,
        val w: Int,
        val h: Int,
        val pages: List<Page>,
        val dishes: List<Dish>,
        val identity: String = "bodega",
        val overlay: String = "english",
        val note: String,
        val visual: Visual? = null,
    )

    @Serializable
    data class ScanOk(val ok: Boolean, val menu: MenuDef, val source: String)

    @Serializable
    data class ScanError(val ok: Boolean, val error: String)

    @Serializable
    private data class ManifestEntry(val id: String, val savedAt: Long, val def: MenuDef)

    private val json = Json { encodeDefaults = false; ignoreUnknownKeys = true }

    // ---------------- entry point ----------------

    /** Runs the full pipeline. Throws with a user-readable message on failure. */
    suspend fun scan(jpegBytes: ByteArray): ScanOk {
        android.util.Log.d("NomadScan", "scan() received ${jpegBytes.size} bytes")
        val id = "scan-" + SimpleDateFormat("MMdd-HHmmss", Locale.US).format(Date())
        val dir = File(context.filesDir, "scans").apply { mkdirs() }

        val bitmap = decodeDownscaled(jpegBytes, MAX_DIMENSION)
            ?: throw ScanException("That photo could not be read — try again.")
        val w = bitmap.width
        val h = bitmap.height
        android.util.Log.d("NomadScan", "decoded bitmap: ${w}x${h} pixels")

        // Keep the photo for the journal; the frontend loads it from /scans/<id>.jpg.
        File(dir, "$id.jpg").outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }

        val ocr = bestOcr(bitmap)
        if (ocr.text.length < 8 || ocr.lines.size < 3) {
            throw ScanException("No menu text found — hold the phone steady over the menu.")
        }
        if (BuildConfig.DEBUG) {
            android.util.Log.i("NomadScan", "OCR ${bitmap.width}x${bitmap.height} lines=" + ocr.lines.joinToString(" | ") { "${it.text}[${it.box.left},${it.box.top},${it.box.right},${it.box.bottom}]" })
        }

        val page = MenuPage(
            ocr.lines.map { line ->
                PageLine(
                    text = line.text,
                    box = PixelBox(line.box.left, line.box.top, line.box.right, line.box.bottom),
                    words = line.words.map { word ->
                        PageWord(word.text, PixelBox(word.box.left, word.box.top, word.box.right, word.box.bottom))
                    },
                )
            },
        )
        // Keep the raw page next to the scan: the decoder can be replayed on it
        // without a camera, which is how the layout rules are tuned.
        runCatching { File(dir, "last-ocr.json").writeText(json.encodeToString(page)) }

        val answer = decodeMenu(ocr, page)
        val decoded: DecodedMenu = answer.menu
        val anchorer = MenuAnchorer()
        val taken = HashSet<Int>()

        // Dishes: printed-name -> OCR line match, colors sampled from the photo.
        val dishList = mutableListOf<Dish>()
        for ((index, dish) in decoded.dishes.withIndex()) {
            if (dish.confidence < MIN_CONFIDENCE) continue
            val hits = answer.lineIndex?.getOrNull(index)?.takeIf { it !in taken }?.let { listOf(it) }
                ?: anchorer.match(dish.localName, ocr, taken) ?: continue
            hits.forEach { taken += it }
            val union = unionRect(hits.map { ocr.lines[it].box })
            dishList += Dish(
                id = "d$index",
                page = 0,
                localName = dish.localName,
                englishName = dish.englishName,
                romanized = dish.romanized.ifBlank { dish.localName },
                priceText = dish.priceText,
                box = pixelBox(union, w, h),
                // The AI leaves this unset so the frontend reads the text; the
                // offline decoder knows and says what each line is.
                kind = answer.kinds?.getOrNull(index),
                confidence = dish.confidence,
                allergens = dish.allergens.mapNotNull(::normalizeAllergen).distinct(),
                dietaryTags = dish.dietaryTags.map { it.trim().lowercase().replace(' ', '_') },
                spiceLevel = spiceInt(dish.spiceLevel),
                variants = dish.variants.mapIndexed { vi, v ->
                    Variant(
                        id = "d${index}v$vi",
                        label = v.englishLabel.ifBlank { v.localLabel },
                        localLabel = v.localLabel,
                        localName = variantLocalName(decoded.menuLanguage, dish.localName, v.localLabel),
                        romanized = v.romanized.ifBlank { dish.romanized },
                        englishName = variantEnglishName(dish.englishName, v.englishLabel),
                        priceText = v.priceText,
                    )
                },
                visual = anchoredVisual(anchorer.sampleStyle(bitmap, union)),
            )
        }
        if (dishList.isEmpty()) {
            throw ScanException("Found text but no clear dishes — try a straighter, closer shot.")
        }

        // Section titles: translated in place, never orderable.
        val sectionTaken = HashSet<Int>()
        for (section in decoded.sections) {
            val hits = anchorer.match(section.localName, ocr, sectionTaken) ?: continue
            hits.forEach { sectionTaken += it }
            val union = unionRect(hits.map { ocr.lines[it].box })
            dishList += Dish(
                id = "h-${dishList.size}",
                page = 0,
                localName = section.localName,
                englishName = section.englishName,
                romanized = section.romanized,
                priceText = "",
                box = pixelBox(union, w, h),
                kind = "heading",
            )
        }

        val lang = normalizeLang(decoded.menuLanguage)
        val paper = anchoredVisual(ColorSampler.sample(bitmap, Rect(0, 0, w, h)))
        val menu = MenuDef(
            id = id,
            name = menuName(decoded, page),
            place = "",
            cuisine = "",
            lang = lang,
            langPair = "${LANG_NATIVE[lang] ?: lang.uppercase()} → EN",
            image = "/scans/$id.jpg",
            w = w,
            h = h,
            pages = listOf(Page("Menu", 0, h)),
            dishes = dishList,
            identity = "bodega",
            overlay = "english",
            note = "Scanned on device",
            visual = paper,
        )

        // Persist for the journal across restarts.
        val manifest = readManifest(dir) + ManifestEntry(id, System.currentTimeMillis(), menu)
        File(dir, MANIFEST).writeText(json.encodeToString(manifest.takeLast(MAX_SAVED)))

        return ScanOk(ok = true, menu = menu, source = if (answer.source == AiSource.ON_DEVICE) "ON_DEVICE" else "IN_CLOUD")
    }

    /** Saved scanned menus (only ones whose photo still exists) for boot-time restore. */
    fun savedMenus(): List<MenuDef> =
        readManifest(File(context.filesDir, "scans"))
            .filter { File(context.filesDir, "scans/${it.id}.jpg").exists() }
            .map { it.def }

    /**
     * The AI decode is the primary path. When it cannot answer — App Check not
     * registered, no connection, model still downloading — the scan still works:
     * the offline decoder reads the same OCR lines into the same menu shape.
     *
     * A blocked cloud is not retried on every scan: the traveller waits seconds
     * for nothing. The cloud is tried again after a short pause.
     */
    private suspend fun decodeMenu(ocr: OcrResult, page: MenuPage): Decoded {
        if (System.currentTimeMillis() > cloudBlockedUntil) {
            val started = System.currentTimeMillis()
            var answer = runCatching { Graph.menuDecoder.decode(ocr.text, promptHint(ocr.script)) }
            val firstError = answer.exceptionOrNull()
            if (answer.isFailure && firstError != null && isCloudBlocked(firstError)) {
                // The attestation can go stale between two scans — the token
                // the cloud remembers expires after an hour. A fresh one is
                // worth one more try before the scan gives the menu to the
                // phone.
                android.util.Log.i("NomadScan", "Cloud refused the attestation — asking for a fresh one")
                refreshAppCheckToken()
                answer = runCatching { Graph.menuDecoder.decode(ocr.text, promptHint(ocr.script)) }
            }
            answer.getOrNull()?.let { hit ->
                if (BuildConfig.DEBUG) {
                    val seconds = (System.currentTimeMillis() - started) / 1000
                    android.util.Log.i(
                        "NomadScan",
                        "Cloud menu: ${hit.value.restaurantContext} || ${hit.value.dishes.size} dishes, " +
                            "${hit.value.sections.size} sections, ${hit.value.menuLanguage}, ${seconds}s",
                    )
                }
                return Decoded(
                    hit.value,
                    hit.source,
                    null,
                    // The cloud keeps the dishes and the section titles apart,
                    // so every dish it lists is a dish to order.
                    List(hit.value.dishes.size) { "dish" },
                )
            }
            val error = answer.exceptionOrNull() ?: firstError
            if (error != null && isCloudBlocked(error)) {
                cloudBlockedUntil = System.currentTimeMillis() + CLOUD_RETRY_MS
                android.util.Log.w("NomadScan", "Cloud AI blocked (${error.message}) — decoding on device")
            } else {
                android.util.Log.w(
                    "NomadScan",
                    "AI decode unavailable (${error?.javaClass?.simpleName}: ${error?.message}) — decoding on device",
                )
            }
        }
        val local = LocalMenuDecoder(Graph.phraseTranslator).decode(page)
        if (BuildConfig.DEBUG) {
            android.util.Log.i(
                "NomadScan",
                "Offline menu: " + local.menu.restaurantContext + " || " +
                    local.menu.dishes.mapIndexed { i, d -> "${d.localName}=${d.priceText}[${local.kinds.getOrNull(i)}]" }.joinToString(" | "),
            )
        }
        return Decoded(local.menu, AiSource.ON_DEVICE, local.lineIndex, local.kinds)
    }

    /**
     * The name the menu goes by in the journal.
     *
     * A menu names the place at the top, in the biggest type it has. The
     * cloud reads that name — and can repair the noise the camera put into
     * it — so it comes first. The printed line itself is the fallback, and
     * the cloud's description of the place is the last resort: a description
     * is not a name.
     */
    private fun menuName(decoded: DecodedMenu, page: MenuPage): String =
        MenuNaming.choose(decoded.restaurantName, printedTitle(page), decoded.restaurantContext)

    /**
     * The name printed at the top of the page.
     *
     * The biggest type of the page is the name of the place; the notes
     * printed around it are smaller.
     */
    private fun printedTitle(page: MenuPage): String? {
        val band = page.height * TITLE_BAND
        val top = page.lines.filter { it.box.top <= band }
        if (top.isEmpty()) return null
        val biggest = top.maxOf { it.box.bottom - it.box.top }
        val title = top.filter { (it.box.bottom - it.box.top) >= biggest * 0.8 }
            .joinToString(" ") { it.text }
            .trim()
        return title.takeIf { it.isNotEmpty() }
    }

    /** App Check / auth failures will not fix themselves between two scans. */
    private fun isCloudBlocked(error: Throwable): Boolean {
        val raw = (error.message ?: "").lowercase()
        return listOf("app check", "appcheck", "401", "403", "permission denied").any { raw.contains(it) }
    }

    /**
     * Asks App Check for a new attestation token.
     *
     * The token the cloud remembers has a life of about an hour; when it is
     * gone the cloud says the token is invalid and the scan would fall back
     * to the phone. A fresh token is one request away, so the scan asks for
     * one and tries again.
     */
    private suspend fun refreshAppCheckToken() {
        runCatching {
            withContext(Dispatchers.IO) {
                Tasks.await(Firebase.appCheck.getToken(true))
            }
        }.onFailure {
            android.util.Log.w("NomadScan", "No fresh attestation token: ${it.message}")
        }
    }

    /** A decoded menu plus where it came from and, offline, which OCR line each dish is. */
    private data class Decoded(
        val menu: DecodedMenu,
        val source: AiSource,
        val lineIndex: List<Int>?,
        val kinds: List<String>?,
    )

    private fun readManifest(dir: File): List<ManifestEntry> = runCatching {
        val f = File(dir, MANIFEST)
        if (!f.exists()) emptyList()
        else json.decodeFromString<List<ManifestEntry>>(f.readText())
    }.getOrDefault(emptyList())

    // ---------------- OCR ----------------

    /**
     * Reads the page with as few passes as it takes.
     *
     * Most menus are written in one script, and the recognizer of that script
     * reads them whole: one pass is enough, and every pass costs seconds on a
     * slow phone. When the page still holds ink that the Latin recognizer
     * could not see — a menu printed in Chinese beside English — the other
     * recognizers run too, and the read that looks most like the page wins.
     */
    private suspend fun bestOcr(bitmap: Bitmap): OcrResult {
        val latin = runCatching { Graph.ocr.recognizeDetailed(bitmap, "en") }.getOrNull()
        if (latin != null && latinReadsThePage(latin, bitmap)) {
            return latin.copy(script = "en")
        }

        val runs = listOf("ja", "zh", "ko").map { script ->
            runCatching { script to Graph.ocr.recognizeDetailed(bitmap, script) }
                .getOrNull()
        }.filterNotNull().toMutableList()
        if (latin != null) runs += "en" to latin
        if (runs.isEmpty()) throw ScanException("The text recognizer is not ready — try again in a moment.")

        fun scriptOf(text: String): String = when {
            text.any { it in '\uAC00'..'\uD7AF' } -> "ko"                       // hangul
            text.any { it in '\u3040'..'\u30FF' } -> "ja"                       // kana proves Japanese
            text.any { it in '\u4E00'..'\u9FFF' } -> "zh"                       // hanzi (kana checked first)
            text.any { it.isLetter() } -> "en"
            else -> "en"
        }

        // Prefer a run whose script markers actually appear in its own text; tie-break by volume.
        val scored = runs.map { (script, result) ->
            val visible = scriptOf(result.text)
            val bonus = when {
                visible == script -> 10_000
                script == "en" && visible == "en" -> 10_000
                else -> 0
            }
            Triple(script, result, result.text.length + bonus)
        }
        val best = scored.maxByOrNull { it.third }!!
        return best.second.copy(script = best.first)
    }

    // ---------------- helpers ----------------

    /**
     * Is the Latin read the whole page?
     *
     * Two things have to hold: the recognizer found lines, and the ink of the
     * page is mostly inside them. Ink left outside is text the Latin
     * recognizer cannot read — the sign of a menu printed in another script.
     */
    private fun latinReadsThePage(result: OcrResult, bitmap: Bitmap): Boolean {
        if (result.lines.size < 3 || result.text.length < 8) return false
        val unread = unreadInkShare(bitmap, result.lines)
        if (BuildConfig.DEBUG) {
            android.util.Log.i(
                "NomadScan",
                "OCR one pass: ${result.lines.size} lines, ${"%.3f".format(unread)} of the ink left unread",
            )
        }
        return unread < UNREAD_INK_LIMIT
    }

    /**
     * The share of the dark pixels of the photo that no recognized line covers.
     *
     * The pixels are read on a coarse grid: the answer only has to tell a page
     * that was read whole from a page that keeps text nobody read.
     */
    private fun unreadInkShare(bitmap: Bitmap, lines: List<OcrLine>): Float = runCatching {
        val w = bitmap.width
        val h = bitmap.height
        val row = IntArray(w)
        var total = 0
        var inside = 0
        var y = 0
        while (y < h) {
            bitmap.getPixels(row, 0, w, 0, y, w, 1)
            var x = 0
            while (x < w) {
                val rgb = row[x]
                val lum = (((rgb shr 16) and 0xFF) * 299 + ((rgb shr 8) and 0xFF) * 587 + (rgb and 0xFF) * 114) / 1000
                if (lum < INK_LIMIT) {
                    total++
                    var covered = false
                    for (line in lines) {
                        val b = line.box
                        if (x >= b.left && x <= b.right && y >= b.top && y <= b.bottom) {
                            covered = true
                            break
                        }
                    }
                    if (covered) inside++
                }
                x += INK_STEP
            }
            y += INK_STEP
        }
        if (total == 0) 0f else (total - inside).toFloat() / total
    }.getOrDefault(1f)

    private fun decodeDownscaled(bytes: ByteArray, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxDim || bounds.outHeight / (sample * 2) >= maxDim) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
        val longest = maxOf(raw.width, raw.height)
        if (longest <= maxDim) return raw
        val scale = maxDim.toFloat() / longest
        return Bitmap.createScaledBitmap(raw, (raw.width * scale).roundToInt(), (raw.height * scale).roundToInt(), true)
    }

    private fun unionRect(rects: List<Rect>): Rect = Rect(
        rects.minOf { it.left },
        rects.minOf { it.top },
        rects.maxOf { it.right },
        rects.maxOf { it.bottom },
    )

    private fun pixelBox(r: Rect, w: Int, h: Int): Box {
        val left = r.left.coerceIn(0, w - 1)
        val top = r.top.coerceIn(0, h - 1)
        val right = r.right.coerceIn(left + 1, w)
        val bottom = r.bottom.coerceIn(top + 1, h)
        return Box(left, top, right - left, bottom - top)
    }

    private fun anchoredVisual(style: eat.nomad.app.visual.StyleProfile?): Visual? {
        style ?: return null
        return Visual(hex(style.background), hex(style.ink))
    }

    private fun hex(argb: Int): String = String.format("#%06x", 0xFFFFFF and argb)

    private fun spiceInt(s: String): Int = when (s.lowercase()) {
        "medium" -> 1
        "hot" -> 2
        "very_hot", "very hot" -> 3
        else -> 0
    }

    private fun normalizeLang(tag: String): String {
        val t = tag.trim().lowercase().replace('_', '-')
        return when {
            t.isEmpty() -> "en"
            t.startsWith("zh") -> "zh"
            t.length > 2 && t[2] == '-' -> t.take(2)
            else -> t.take(2).ifBlank { "en" }
        }
    }

    private fun promptHint(script: String): String = SCRIPT_NAME[script] ?: "the menu's original language"

    private fun variantLocalName(lang: String, dishName: String, label: String): String = when (lang.take(2)) {
        "ja" -> "$dishName$label"
        "zh" -> "$dishName（$label）"
        else -> "$dishName $label"
    }

    private fun variantEnglishName(dishEnglish: String, label: String): String =
        label.ifBlank { dishEnglish }.let { "$dishEnglish · $it" }

    private fun normalizeAllergen(raw: String): String? {
        val a = raw.trim().lowercase()
        return when {
            a.contains("peanut") -> "peanuts"
            a.contains("nut") -> "tree nuts"
            a.contains("shellfish") || a.contains("crustacean") || a.contains("mollus") ||
                a.contains("shrimp") || a.contains("prawn") || a.contains("crab") || a.contains("lobster") -> "shellfish"
            a.contains("fish") -> "fish"
            a.contains("dairy") || a.contains("milk") -> "dairy"
            a.contains("egg") -> "egg"
            a.contains("gluten") || a.contains("wheat") -> "gluten"
            a.contains("soy") || a.contains("soya") -> "soy"
            a.contains("sesame") -> "sesame"
            else -> null
        }
    }

    companion object {
        private const val MANIFEST = "manifest.json"
        private const val MAX_DIMENSION = 1600
        private const val MIN_CONFIDENCE = 0.5
        private const val MAX_SAVED = 24

        /** How dark a pixel has to be to count as ink on the page. */
        private const val INK_LIMIT = 140

        /** The grid the ink is counted on: every third pixel is enough. */
        private const val INK_STEP = 3

        /**
         * How much of the page may stay unread before the other recognizers
         * are asked as well. A page printed in one script leaves a few marks
         * of ornament unread; a page in two scripts leaves whole lines.
         */
        private const val UNREAD_INK_LIMIT = 0.2f

        /** How long a blocked cloud stays skipped before it is tried again. */
        private const val CLOUD_RETRY_MS = 5 * 60_000L

        /** The band of the page, from the top, where the name is printed. */
        private const val TITLE_BAND = 0.18f

        /** Set when the cloud refused us (App Check, quota, auth). */
        @Volatile
        private var cloudBlockedUntil = 0L

        private val SCRIPT_NAME = mapOf(
            "ja" to "Japanese", "ko" to "Korean", "zh" to "Chinese", "en" to "the menu's language",
        )
        private val LANG_NATIVE = mapOf(
            "ja" to "日本語", "ko" to "한국어", "zh" to "中文", "es" to "Español", "fr" to "Français",
            "it" to "Italiano", "de" to "Deutsch", "pt" to "Português", "ru" to "Русский",
            "th" to "ไทย", "vi" to "Tiếng Việt", "tr" to "Türkçe", "id" to "Bahasa Indonesia",
            "ms" to "Bahasa Melayu", "ar" to "عربي", "ur" to "اردو", "en" to "EN",
        )
    }
}

class ScanException(message: String) : Exception(message)
