package eat.nomad.app.web

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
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
import eat.nomad.app.ai.ScriptCensus
// The frontend's own box shape is called Box here; the OCR geometry is not.
import eat.nomad.app.ai.Box as PixelBox
import eat.nomad.app.visual.ColorSampler
import eat.nomad.app.visual.MenuAnchorer
import eat.nomad.app.translate.DishNameTranslator
import eat.nomad.app.translate.TranslationQuality
import eat.nomad.app.ocr.OcrLine
import eat.nomad.app.ocr.OcrResult
import eat.nomad.app.ocr.OcrWord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Camera frame -> the exact MenuDef JSON the web frontend consumes.
 *
 * Pipeline (on-device):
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

    /** Guards the scan-name reservation: two scans can start in the same second. */
    private val idLock = Any()

    /** Guards the journal file: a scan and a late translation may both rewrite it. */
    private val manifestLock = Any()

    /** The one-time pack prefetch runs once per app start. */
    @Volatile
    private var prefetchStarted = false

    /**
     * Called with a rewritten journal entry when a late translation lands, so
     * the page showing that menu can swap in the English names without a
     * restart. Set once by the bridge.
     */
    var onMenuUpdated: ((MenuDef) -> Unit)? = null

    /** Names claimed by scans whose photo is not on disk yet. */
    private val liveScanIds = mutableSetOf<String>()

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
        /**
         * True when the menu kept its printed names because the English model
         * was not on the phone yet. The page says so instead of printing the
         * same name twice, and the flag clears when the pack lands and the
         * journal entry is rewritten.
         */
        val englishPending: Boolean = false,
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
    suspend fun scan(jpegBytes: ByteArray, stages: ScanStages = ScanStages {}): ScanOk {
        val scanStarted = System.currentTimeMillis()
        android.util.Log.d("NomadScan", "scan() received ${jpegBytes.size} bytes")
        stages.report(ScanStage.Reading)
        val dir = File(context.filesDir, "scans").apply { mkdirs() }
        // The name is the second of the scan, which is how the photo and its
        // journal entry stay together. Two scans in one second — a retry, a
        // fast double tap — would otherwise overwrite each other.
        val id = synchronized(idLock) {
            val base = "scan-" + SimpleDateFormat("MMdd-HHmmss", Locale.US).format(Date())
            val name = uniqueScanId(base) { File(dir, "$it.jpg").exists() || it in liveScanIds }
            liveScanIds += name
            name
        }

        val bitmap = decodeDownscaled(jpegBytes, MAX_DIMENSION)
            ?: throw ScanException("That photo could not be read — try again.")
        val w = bitmap.width
        val h = bitmap.height
        android.util.Log.d("NomadScan", "decoded bitmap: ${w}x${h} pixels")
        android.util.Log.i("NomadScan", "stage=decodeBitmap ms=${System.currentTimeMillis() - scanStarted}")

        // Keep the photo for the journal; the frontend loads it from /scans/<id>.jpg.
        File(dir, "$id.jpg").outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        // The file now claims the name; the in-memory reservation is redundant.
        synchronized(idLock) { liveScanIds -= id }

        val ocr = bestOcr(bitmap)
        android.util.Log.i("NomadScan", "stage=ocr ms=${System.currentTimeMillis() - scanStarted} lines=${ocr.lines.size}")
        if (ocr.text.length < 8 || ocr.lines.size < 3) {
            throw ScanException("No menu text found — hold the phone steady over the menu.")
        }
        if (BuildConfig.DEBUG) {
            android.util.Log.i("NomadScan", "OCR ${bitmap.width}x${bitmap.height} lines=" + ocr.lines.joinToString(" | ") { "${it.text}[${it.box.left},${it.box.top},${it.box.right},${it.box.bottom}]" })
        }

        // Keep OCR line order and MenuPage line indices identical. The local
        // decoder returns anchors as line indices, which the overlay builder
        // resolves back to these exact OCR boxes.
        // Drop lines printed vertically (height > 3× width) — these are
        // restaurant name bands or decorative text that run along the side of
        // the menu and corrupt heading and dish anchoring for every other line.
        val orderedOcr = ocr.copy(lines = ocr.lines
            .filter { line ->
                val lw = (line.box.right - line.box.left).coerceAtLeast(1)
                val lh = (line.box.bottom - line.box.top).coerceAtLeast(1)
                lh <= lw * 3
            }
            .sortedWith(compareBy<OcrLine> { it.box.top }.thenBy { it.box.left }))
        val page = MenuPage(
            orderedOcr.lines.map { line ->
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

        stages.report(ScanStage.Translating)
        val answer = decodeMenu(orderedOcr, page)
        android.util.Log.i("NomadScan", "stage=decode ms=${System.currentTimeMillis() - scanStarted} source=${answer.source}")
        stages.report(ScanStage.Arranging)
        val decoded: DecodedMenu = answer.menu
        val anchorer = MenuAnchorer()
        // A printed OCR line can contain several side-by-side entries (for
        // example a two-column Chinese menu). A line is therefore not an
        // exclusive anchor; only the exact word boxes of an entry should be.
        // Offline entries already carry their line indices and can safely
        // share one when their printed names occupy distinct horizontal areas.
        val taken = HashSet<Int>()

        android.util.Log.i("NomadScan", "Anchoring: decoder returned ${decoded.dishes.size} dishes (source=${answer.source})")

        // Dishes: printed-name -> OCR line match, colors sampled from the photo.
        val dishList = mutableListOf<Dish>()
        var skippedConfidence = 0
        var skippedAnchor = 0
        for ((index, dish) in decoded.dishes.withIndex()) {
            if (dish.confidence < MIN_CONFIDENCE) {
                skippedConfidence++
                android.util.Log.d("NomadScan", "  dish $index SKIP: confidence=${dish.confidence} < $MIN_CONFIDENCE ('${dish.localName}')")
                continue
            }
            // Resolve against the final ordered OCR lines by text. Decoder line
            // indices can become stale when title/category filtering removes
            // entries, causing labels to land on unrelated printed lines.
            val wordBox = anchorer.matchWords(dish.localName, orderedOcr)
            val hits = if (wordBox == null) anchorer.match(dish.localName, orderedOcr, taken) else emptyList()
            if (wordBox == null && hits == null) {
                skippedAnchor++
                android.util.Log.d("NomadScan", "  dish $index SKIP: no word or line anchor ('${dish.localName}')")
            }
            val union = wordBox ?: hits?.let { matched ->
                matched.forEach { taken += it }
                unionRect(matched.map { orderedOcr.lines[it].box })
            } ?: continue
            dishList += Dish(
                id = "d$index",
                page = 0,
                localName = dish.localName,
                englishName = dish.englishName,
                romanized = dish.romanized.ifBlank { dish.localName },
                priceText = dish.priceText,
                box = pixelBox(union, w, h),
                // Offline labels remain anchored to recognized text on the photo.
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
        // When ML Kit merges a dense page into a few headings/column blobs,
        // the layout decoder may find no orderable entries. Keep the scan
        // readable by surfacing its actual OCR words at their own boxes rather
        // than returning a successful menu with no dish overlays.
        val needsRawOcr = answer.source == AiSource.ON_DEVICE && dishList.none { it.kind != "heading" }
        if (needsRawOcr) {
            dishList.clear()
            val seen = HashSet<String>()
            var fallbackIndex = 0
            for (line in page.lines) {
                val candidates = line.words.ifEmpty {
                    listOf(PageWord(line.text, line.box))
                }
                for (word in candidates) {
                    val text = word.text.trim()
                    val letters = text.count(Char::isLetter)
                    if (letters == 0 || text.length > 16 || repeatedGlyph(text) || !seen.add(text)) continue
                    val box = Rect(word.box.left, word.box.top, word.box.right, word.box.bottom)
                    if (box.width() <= 0 || box.height() <= 0) continue
                    dishList += Dish(
                        id = "ocr-${fallbackIndex++}", page = 0,
                        // Only the printed word was read: there is no English
                        // name to show, and repeating the printed word there
                        // would read as a translation that never happened.
                        localName = text, englishName = "", romanized = text,
                        priceText = "", box = pixelBox(box, w, h),
                        kind = "dish", confidence = 0.52,
                    )
                }
            }
            android.util.Log.w("NomadScan", "Offline layout found no dishes; showing ${dishList.size} raw OCR word overlays")
        }
        if (dishList.isEmpty()) {
            android.util.Log.w("NomadScan", "ERROR: no OCR words to display. Skipped: $skippedConfidence by confidence, $skippedAnchor by anchoring. OCR had ${ocr.lines.size} lines.")
            throw ScanException("No readable menu words found. Try a closer, sharper photo.")
        }
        android.util.Log.i("NomadScan", "stage=anchor ms=${System.currentTimeMillis() - scanStarted} decoded=${decoded.dishes.size} anchored=${dishList.size} skipped=$skippedAnchor")

        // Section titles: translated in place, never orderable.
        val sectionTaken = HashSet<Int>()
        for (section in decoded.sections) {
            val hits = anchorer.match(section.localName, orderedOcr, sectionTaken) ?: continue
            hits.forEach { sectionTaken += it }
            val union = unionRect(hits.map { orderedOcr.lines[it].box })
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
            note = if (needsRawOcr) "Showing detected text; dish matching was uncertain" else "Scanned on device",
            visual = paper,
            // A menu that could not be translated inside the scan says so;
            // the pack is already downloading and the journal entry is
            // rewritten the moment it lands. A menu the dish vocabulary
            // already translated has nothing to wait for.
            englishPending = lang != "en" && !answer.translated &&
                dishList.any { it.englishName == it.localName },
        )

        // Persist for the journal across restarts.
        synchronized(manifestLock) {
            val manifest = readManifest(dir) + ManifestEntry(id, System.currentTimeMillis(), menu)
            File(dir, MANIFEST).writeText(json.encodeToString(manifest.takeLast(MAX_SAVED)))
        }

        return ScanOk(ok = true, menu = menu, source = if (answer.source == AiSource.ON_DEVICE) "ON_DEVICE" else "IN_CLOUD")
    }

    private fun repeatedGlyph(text: String): Boolean {
        val glyphs = text.filter(Char::isLetter).groupingBy { it }.eachCount()
        return glyphs.isNotEmpty() && glyphs.maxOf { it.value } >= 5 &&
            glyphs.maxOf { it.value }.toFloat() / glyphs.values.sum() > 0.65f
    }

    /** Saved scanned menus (only ones whose photo still exists) for boot-time restore. */
    fun savedMenus(): List<MenuDef> = synchronized(manifestLock) {
        readManifest(File(context.filesDir, "scans"))
            .filter { File(context.filesDir, "scans/${it.id}.jpg").exists() }
            .map { it.def }
    }

    /**
     * Cloud decode first, on-device decode as the fallback.
     *
     * Online is the default: Gemini reads the page whole, repairs camera
     * noise, and translates the menu. But the phone must never be the reason
     * a traveller cannot read a menu, so every cloud failure — no connection,
     * App Check not attested, quota gone, model missing, or an answer that
     * lost most of the entries — falls through to the offline decoder below,
     * which reads the very same OCR lines with no network at all.
     *
     * A blocked cloud is not retried on every scan: the traveller waits
     * seconds for nothing. The cloud is tried again after a short pause.
     */
    private suspend fun decodeMenu(ocr: OcrResult, page: MenuPage): Decoded {
        if (System.currentTimeMillis() > cloudBlockedUntil && Graph.hasValidatedInternet()) {
            val started = System.currentTimeMillis()
            var answer = runCatching {
                withTimeout(CLOUD_TIMEOUT_MS) { Graph.menuDecoder.decode(ocr.text, promptHint(ocr.script)) }
            }
            val firstError = answer.exceptionOrNull()
            if (answer.isFailure && firstError != null && isCloudBlocked(firstError)) {
                // The attestation can go stale between two scans — the token
                // the cloud remembers expires after an hour. A fresh one is
                // worth one more try before the scan gives the menu to the
                // phone.
                android.util.Log.i("NomadScan", "Cloud refused the attestation — asking for a fresh one")
                refreshAppCheckToken()
                answer = runCatching {
                    withTimeout(CLOUD_TIMEOUT_MS) { Graph.menuDecoder.decode(ocr.text, promptHint(ocr.script)) }
                }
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
                if (cloudAnswerLooksComplete(hit.value, page)) {
                    return Decoded(
                        hit.value,
                        hit.source,
                        null,
                        // The cloud keeps the dishes and the section titles
                        // apart, so every dish it lists is a dish to order.
                        List(hit.value.dishes.size) { "dish" },
                    )
                }
                android.util.Log.w(
                    "NomadScan",
                    "Cloud answer kept only ${hit.value.dishes.size} dishes — decoding on device instead",
                )
            }
            val error = answer.exceptionOrNull() ?: firstError
            if (error != null && isCloudBlocked(error)) {
                cloudBlockedUntil = System.currentTimeMillis() + CLOUD_RETRY_MS
                android.util.Log.w("NomadScan", "Cloud AI blocked (${error.message}) — decoding on device")
            } else if (error != null) {
                android.util.Log.w(
                    "NomadScan",
                    "AI decode unavailable (${error.javaClass.simpleName}: ${error.message}) — decoding on device",
                )
            }
        }
        val local = LocalMenuDecoder(Graph.phraseTranslator).decode(page)
        if (!local.translated) {
            // The pair is not on the phone yet, so this menu keeps its printed
            // names. Fetch the model in the background: the next menu in this
            // language then reads in English, and this scan never waits.
            prepareTranslationLater(local.menu.menuLanguage)
        }
        if (BuildConfig.DEBUG) {
            android.util.Log.i(
                "NomadScan",
                "Offline menu: " + local.menu.restaurantContext + " || " +
                    local.menu.dishes.mapIndexed { i, d -> "${d.localName}=${d.priceText}[${local.kinds.getOrNull(i)}]" }.joinToString(" | "),
            )
        }
        return Decoded(local.menu, AiSource.ON_DEVICE, local.lineIndex, local.kinds, local.translated)
    }

    /** Reject a technically successful cloud response that lost nearly all menu entries. */
    private fun cloudAnswerLooksComplete(menu: DecodedMenu, page: MenuPage): Boolean {
        val textLines = page.lines.count { line ->
            line.words.any { word -> word.text.any(Char::isLetter) }
        }
        val minimum = when {
            textLines >= 20 -> 4
            textLines >= 10 -> 3
            else -> 1
        }
        return menu.dishes.size >= minimum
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
        /** False when the on-device pass had to keep the printed names. */
        val translated: Boolean = true,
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

        fun pageScriptOf(sources: List<Pair<String, OcrResult>>): String =
            when (val script = ScriptCensus.language(sources.joinToString("\n") { it.second.text })) {
                "latin" -> "en"
                // The Arabic recognizer reads Persian and Urdu as well.
                "ur", "fa" -> "ar"
                else -> script
            }

        // The page is written in the script that is the census of everything
        // the CJK passes read, not in the script of a handful of glyphs one
        // pass invented: a Chinese page read by the Korean model returns a
        // few hangul from noise, and that must not rename the page.
        val cjkScript = pageScriptOf(runs)
        val cjkRead = cjkScript in setOf("ja", "zh", "ko")

        // ML Kit has no Arabic model, so the Tesseract pass reads Arabic
        // menus — and Arabic beside English — entirely on the device. It is
        // a slow pass, so it only runs when the CJK recognizers did not
        // already read the page in their own script.
        if (!cjkRead) {
            runCatching { Graph.arabicOcr.recognize(bitmap) }
                .onFailure { android.util.Log.w("NomadScan", "Arabic pass failed: ${it.message}") }
                .getOrNull()
                ?.takeIf { it.lines.isNotEmpty() }
                ?.let { runs += "ar" to it }
        }
        if (latin != null) runs += "en" to latin
        if (runs.isEmpty()) throw ScanException("The text recognizer is not ready — try again in a moment.")

        val pageScript = pageScriptOf(runs)

        // The read that sees the most of the page wins. A pass that catches
        // only a watermark or a phone number covers almost none of the ink,
        // however many characters it returns. The recognizer of the script
        // the page is actually written in earns a bonus, so a read full of
        // another script's noise cannot outvote the real menu.
        val scored = runs.map { (script, result) ->
            val coverage = 1f - unreadInkShare(bitmap, result.lines)
            val inScript = script == pageScript
            if (BuildConfig.DEBUG) {
                android.util.Log.i(
                    "NomadScan",
                    "OCR pass $script: ${result.lines.size} lines, ${result.text.length} chars, " +
                        "page reads $pageScript, covers ${"%.3f".format(coverage)}",
                )
            }
            Triple(script, result, (coverage + if (inScript) 0.5f else 0f) * 1_000_000.0 + result.text.length)
        }
        val best = scored.maxByOrNull { it.third }!!
        val chosen = best.second.copy(script = best.first)
        // A dense Chinese menu is laid out as columns of short rows, and the
        // recognizer sometimes takes each column of characters for vertical
        // writing: one tall line per column, no dish left to read. A short
        // horizontal slice of the page cannot hold a column, so the rows come
        // back in reading order; slices are read with a one-row overlap.
        if (chosen.script == "zh") {
            reflowTallChinese(bitmap, chosen)?.let { return it }
        }
        return chosen
    }

    /**
     * Re-reads a page the Chinese recognizer saw as vertical columns, slice by
     * slice, and returns the rows it found — or null when the page was not
     * read vertically (or the slices read no better).
     */
    private suspend fun reflowTallChinese(bitmap: Bitmap, result: OcrResult): OcrResult? {
        val tall = result.lines.filter { it.box.height() > it.box.width() * 1.6f }
        if (tall.size < 6 || tall.size * 2 < result.lines.size) return null
        val pitches = tall.map { line ->
            line.box.height().toFloat() / line.text.count { !it.isWhitespace() }.coerceAtLeast(1)
        }
        val pitch = pitches.sorted()[pitches.size / 2].coerceIn(18f, 200f)
        val sliceHeight = (pitch * 5).roundToInt().coerceIn(160, 900)
        val step = (pitch * 4).roundToInt().coerceAtLeast(2)

        val rows = mutableListOf<OcrLine>()
        var passes = 0
        var top = 0
        while (top < bitmap.height && passes < 16) {
            val height = minOf(sliceHeight, bitmap.height - top)
            if (height < pitch * 2) break
            val slice = Bitmap.createBitmap(bitmap, 0, top, bitmap.width, height)
            val read = runCatching { Graph.ocr.recognizeDetailed(slice, "zh") }.getOrNull()
            if (slice !== bitmap) slice.recycle()
            if (read != null) {
                read.lines
                    // A column read vertically can reach across the whole
                    // slice: those lines hold no row, so they add nothing.
                    .filter { it.box.width() >= it.box.height() * 0.6f }
                    .forEach { line ->
                        val box = Rect(line.box.left, line.box.top + top, line.box.right, line.box.bottom + top)
                        val moved = OcrLine(
                            line.text,
                            box,
                            line.words.map { word ->
                                OcrWord(
                                    word.text,
                                    Rect(word.box.left, word.box.top + top, word.box.right, word.box.bottom + top),
                                )
                            },
                        )
                        // A row in the overlap is read by two slices: keep the
                        // longer of the two reads.
                        val same = rows.indexOfFirst { kept -> overlapShare(kept.box, box) > 0.6f }
                        if (same == -1) rows += moved
                        else if (moved.text.length > rows[same].text.length) rows[same] = moved
                    }
            }
            passes++
            top += step
        }
        if (rows.isEmpty() || rows.size < result.lines.size) return null
        if (BuildConfig.DEBUG) {
            android.util.Log.i("NomadScan", "reflow: rows=${rows.size} slices=$passes")
        }
        return OcrResult(rows.joinToString("\n") { it.text }, rows, "zh")
    }

    /** The share of the smaller box that both boxes cover. */
    private fun overlapShare(a: Rect, b: Rect): Float {
        val w = minOf(a.right, b.right) - maxOf(a.left, b.left)
        val h = minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)
        if (w <= 0 || h <= 0) return 0f
        val smaller = minOf(a.width() * a.height(), b.width() * b.height())
        if (smaller <= 0) return 0f
        return (w * h).toFloat() / smaller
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
        val columns = (w + INK_STEP - 1) / INK_STEP
        val rows = (h + INK_STEP - 1) / INK_STEP
        // Mark OCR coverage once on the same coarse grid used for pixel
        // sampling. The previous implementation scanned every OCR rectangle
        // for every sampled pixel (O(pixels * lines)); dense menus could keep
        // the scan on the "Reading dishes" screen long enough to be killed.
        val covered = BooleanArray(columns * rows)
        for (line in lines) {
            val left = (line.box.left / INK_STEP).coerceIn(0, columns - 1)
            val right = (line.box.right / INK_STEP).coerceIn(left, columns - 1)
            val top = (line.box.top / INK_STEP).coerceIn(0, rows - 1)
            val bottom = (line.box.bottom / INK_STEP).coerceIn(top, rows - 1)
            for (gy in top..bottom) {
                val start = gy * columns + left
                covered.fill(true, start, start + right - left + 1)
            }
        }
        val row = IntArray(w)
        var total = 0
        var inside = 0
        var y = 0
        var gridY = 0
        while (y < h) {
            bitmap.getPixels(row, 0, w, 0, y, w, 1)
            var x = 0
            var gridX = 0
            while (x < w) {
                val rgb = row[x]
                val lum = (((rgb shr 16) and 0xFF) * 299 + ((rgb shr 8) and 0xFF) * 587 + (rgb and 0xFF) * 114) / 1000
                if (lum < INK_LIMIT) {
                    total++
                    if (covered[gridY * columns + gridX]) inside++
                }
                x += INK_STEP
                gridX++
            }
            y += INK_STEP
            gridY++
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
        val oriented = runCatching {
            val orientation = ExifInterface(bytes.inputStream()).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
            val matrix = Matrix().apply {
                when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
                    ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
                    ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
                    ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
                    ExifInterface.ORIENTATION_TRANSPOSE -> { postRotate(90f); postScale(-1f, 1f) }
                    ExifInterface.ORIENTATION_TRANSVERSE -> { postRotate(270f); postScale(-1f, 1f) }
                }
            }
            if (matrix.isIdentity) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        }.getOrElse { raw }
        val longest = maxOf(oriented.width, oriented.height)
        if (longest > maxDim) {
            val scale = maxDim.toFloat() / longest
            return Bitmap.createScaledBitmap(oriented, (oriented.width * scale).roundToInt(), (oriented.height * scale).roundToInt(), true)
        }
        // A menu cropped from a screenshot, a chat or a web page is small
        // enough that ML Kit merges neighbouring columns into one line and
        // reads single characters out of order. The recognizer needs type
        // with some height to it: upscale the small photo before reading it.
        if (longest >= MIN_OCR_DIMENSION) return oriented
        val upscale = minOf(MAX_UPSCALE, MIN_OCR_DIMENSION.toFloat() / longest)
        return Bitmap.createScaledBitmap(
            oriented,
            (oriented.width * upscale).roundToInt(),
            (oriented.height * upscale).roundToInt(),
            true,
        )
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

    /**
     * Fetches the translation model for a menu that had to keep its printed
     * names. Runs off the scan's coroutine, so nobody waits on the download.
     *
     * When the pack lands, the menus already saved in that language are
     * rewritten in place: the scan that could not wait still reads in English
     * the next time the journal opens.
     */
    private fun prepareTranslationLater(lang: String) {
        val target = normalizeLang(lang)
        if (target == "en") return
        Graph.appScope.launch {
            val ready = runCatching { Graph.phraseTranslator.prepare(target, "en") }.getOrDefault(false)
            android.util.Log.i("NomadScan", "translation pack for $target ready=$ready")
            if (ready) retranslateSaved(target)
        }
    }

    /** Rewrites the saved menus of one language after its pack has arrived. */
    private suspend fun retranslateSaved(lang: String) {
        val dir = File(context.filesDir, "scans")
        val entries = synchronized(manifestLock) { readManifest(dir) }
        if (entries.isEmpty()) return
        var changed = false
        val changedMenus = mutableListOf<MenuDef>()
        val updated = entries.map { entry ->
            val def = entry.def
            if (normalizeLang(def.lang) != lang) return@map entry
            val names = def.dishes.map { it.localName }.distinct()
            val english = runCatching {
                Graph.phraseTranslator.translateAllIfReady(names, lang, "en")
            }.getOrNull()
            val byName = english?.let { names.zip(it).toMap() } ?: emptyMap()
            // A model that answers with the printed word, or with the same
            // word in the menu's own script, did not translate: the English
            // column keeps waiting instead of repeating the printed name.
            val modelWorks = names.any { name ->
                byName[name]?.let { TranslationQuality.isTranslation(name, it) } == true
            }
            val dishes = def.dishes.map { dish ->
                // The dish vocabulary reads a Chinese name without any model
                // at all, and reads it better than the phrase model would.
                DishNameTranslator.translate(dish.localName, lang)?.let { own ->
                    return@map dish.copy(englishName = own)
                }
                val en = byName[dish.localName] ?: return@map dish
                when {
                    // Same rule as the scan: the phrase model is not asked
                    // to translate a line the vocabulary cannot read a dish
                    // in (a Chinese heading, the labels of an order form).
                    !DishNameTranslator.recognizes(dish.localName, lang) -> dish
                    TranslationQuality.isTranslation(dish.localName, en) -> dish.copy(englishName = en)
                    modelWorks && TranslationQuality.isEcho(dish.localName, en) -> dish.copy(englishName = en)
                    else -> dish
                }
            }
            // Nothing new to write, and no "still translating" flag to clear.
            if (dishes == def.dishes && !def.englishPending) return@map entry
            changed = true
            // The pack is on the phone now, so the menu is no longer "still
            // downloading": what it could not translate is shown as
            // unavailable, which is honest.
            val newDef = def.copy(dishes = dishes, englishPending = false)
            changedMenus += newDef
            entry.copy(def = newDef)
        }
        if (!changed) return
        synchronized(manifestLock) { File(dir, MANIFEST).writeText(json.encodeToString(updated)) }
        android.util.Log.i("NomadScan", "re-translated saved menus in $lang")
        // The page may be showing one of these menus right now; hand it the
        // English names instead of making the traveller restart the app.
        changedMenus.forEach { def -> runCatching { onMenuUpdated?.invoke(def) } }
    }

    /**
     * Brings the journal's menus into English using the packs on the phone,
     * and fetches the newest missing ones. Runs once per app start, on the
     * app's own coroutine.
     *
     * Only menus that are still waiting for English are considered, and only
     * the newest [PREFETCH_LANGUAGES] downloads start automatically: a phone
     * that has eaten in a dozen languages should not pull a gigabyte on
     * launch. A pack that is already on the phone costs nothing, so every
     * language that has one is rewritten right away.
     */
    suspend fun prefetchSavedTranslations() {
        if (prefetchStarted) return
        // A launch before the network is validated must not use up the one
        // attempt: the phone often reports "no internet" for the first half
        // minute after boot. Retry quietly in the background.
        var online = Graph.hasValidatedInternet()
        var tries = 0
        while (!online && tries < 3) {
            delay(30_000)
            online = Graph.hasValidatedInternet()
            tries++
        }
        if (!online) return
        prefetchStarted = true
        val langs = synchronized(manifestLock) { readManifest(File(context.filesDir, "scans")) }
            .filter { entry ->
                entry.def.lang != "en" && entry.def.dishes.any { it.englishName == it.localName }
            }
            .map { normalizeLang(it.def.lang) }
            .filter { Graph.phraseTranslator.supported(it) }
            .distinct()
            // The journal is oldest-first; the newest language is the one
            // most likely to be on tonight's table.
            .reversed()
        var fetched = 0
        for (lang in langs) {
            val ready = runCatching { Graph.phraseTranslator.isReady(lang, "en") }.getOrDefault(false)
            if (ready) {
                retranslateSaved(lang)
                continue
            }
            if (fetched >= PREFETCH_LANGUAGES) continue
            fetched++
            // One stalled model must not stop the languages behind it.
            val arrived = withTimeoutOrNull(PREFETCH_TIMEOUT_MS) {
                runCatching { Graph.phraseTranslator.prepare(lang, "en") }.getOrDefault(false)
            } ?: false
            android.util.Log.i("NomadScan", "prefetched pack $lang ready=$arrived")
            if (arrived) retranslateSaved(lang)
        }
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
        /** Rows of a vertical read that one re-read slice may hold. */
        private const val ROWS_PER_SLICE = 5
        private const val MAX_DIMENSION = 3200
        /** Below this long edge a photo is enlarged for the recognizer. */
        private const val MIN_OCR_DIMENSION = 1800
        /** Never blow a thumbnail up more than this: pixels, not detail. */
        private const val MAX_UPSCALE = 3f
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

        /** The band of the page, from the top, where the name is printed. */
        private const val TITLE_BAND = 0.18f

        /** How long a blocked cloud stays skipped before it is tried again. */
        private const val CLOUD_RETRY_MS = 5 * 60_000L

        /** How many of the journal's languages are prefetched on app start. */
        private const val PREFETCH_LANGUAGES = 3

        /** How long one prefetched model may take before the next is tried. */
        private const val PREFETCH_TIMEOUT_MS = 4 * 60_000L

        /** How long the cloud gets before the scan is decoded on the phone. */
        private const val CLOUD_TIMEOUT_MS = 25_000L

        /** Set when the cloud refused us (App Check, quota, auth). */
        @Volatile
        private var cloudBlockedUntil = 0L

        private val SCRIPT_NAME = mapOf(
            "ja" to "Japanese", "ko" to "Korean", "zh" to "Chinese",
            "ar" to "Arabic", "ur" to "Urdu", "en" to "the menu's language",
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

/**
 * A scan name nobody is using: the plain timestamp, or the next free number
 * after it.
 *
 * The name ties a photo to its journal entry, so two scans that start within
 * the same second must not share one — the second would overwrite the first.
 */
internal fun uniqueScanId(base: String, taken: (String) -> Boolean): String {
    if (!taken(base)) return base
    var n = 2
    while (taken("$base-$n")) n++
    return "$base-$n"
}
