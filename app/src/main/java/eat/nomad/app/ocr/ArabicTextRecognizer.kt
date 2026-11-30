package eat.nomad.app.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Offline Arabic-script OCR (Tesseract 5, `ara+eng` models bundled in the APK).
 *
 * ML Kit's on-device text recognizers cover Latin, Chinese, Japanese, Korean
 * and Devanagari — not Arabic. Menus in Egypt, the Gulf and the Levant are
 * printed in Arabic (often beside English), so the scan pipeline asks this
 * engine for a second read whenever the Latin recognizer leaves ink unread.
 *
 * Fully offline: the trained data ships in assets and is copied once into the
 * app's private storage. No language model is downloaded.
 *
 * Output has the same shape as ML Kit's ([OcrResult]): line text plus the
 * exact pixel box of every word, so the menu decoder and the photo anchors
 * work unchanged.
 */
class ArabicTextRecognizer(private val context: Context) {

    private var api: TessBaseAPI? = null
    private val mutex = Mutex()

    /**
     * Reads the page. The engine is shared and not thread-safe, so scans
     * serialize here; the pipeline only runs one scan at a time anyway.
     */
    suspend fun recognize(bitmap: Bitmap): OcrResult = withContext(Dispatchers.Default) {
        mutex.withLock { read(bitmap) }
    }

    private fun read(bitmap: Bitmap): OcrResult {
        val engine = engine() ?: throw IllegalStateException(
            "The Arabic OCR model could not be prepared — the menu is left to the other recognizers."
        )
        val longest = max(bitmap.width, bitmap.height)
        // Tesseract wants letters roughly 30px tall. A menu photographed from
        // across the table is far smaller than that, so small pages are
        // enlarged; a huge page is capped so the pass stays quick.
        val scale = when {
            longest > TESS_MAX_DIM -> TESS_MAX_DIM.toFloat() / longest
            longest < TESS_MIN_DIM -> minOf(TESS_MIN_DIM.toFloat() / longest, MAX_UPSCALE)
            else -> 1f
        }
        val image = if (scale != 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).roundToInt(),
                (bitmap.height * scale).roundToInt(),
                true,
            )
        } else {
            bitmap
        }
        try {
            engine.setImage(image)
            engine.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO)
            // Asking the result for its text runs the recognition.
            engine.getUTF8Text()
            val iterator = engine.resultIterator
                ?: return OcrResult("", emptyList(), "ar")

            data class Word(val text: String, val box: Rect)
            val words = mutableListOf<Word>()
            iterator.begin()
            do {
                val raw = iterator.getUTF8Text(LEVEL_WORD)?.trim().orEmpty()
                // Punctuation and stray marks ("——", "|", "©") are not words;
                // keeping them only splits a dish name in two.
                if (!raw.any { it.isLetterOrDigit() }) continue
                if (iterator.confidence(LEVEL_WORD) < MIN_CONFIDENCE) continue
                val box = iterator.getBoundingRect(LEVEL_WORD) ?: continue
                if (box.width() <= 0 || box.height() <= 0) continue
                words += Word(normalizeDigits(raw), box)
            } while (iterator.next(LEVEL_WORD))
            iterator.delete()

            if (words.isEmpty()) return OcrResult("", emptyList(), "ar")

            // Rebuild the rows ourselves. Tesseract's own line boxes stretch
            // over rules and columns, which joined a printed dash to a dish on
            // another row; a plain vertical-center cluster does not.
            val rows = mutableListOf<MutableList<Word>>()
            for (word in words.sortedWith(compareBy<Word> { it.box.centerY() }.thenBy { it.box.left })) {
                val row = rows.firstOrNull { members ->
                    val ref = members.first().box
                    val overlap = verticalOverlap(ref, word.box)
                    overlap > 0 && overlap >= minOf(ref.height(), word.box.height()) * ROW_OVERLAP
                }
                if (row != null) row += word else rows += mutableListOf(word)
            }

            val sx = 1f / scale
            val lines = rows.sortedBy { row -> row.minOf { it.box.top } }.map { members ->
                val arabic = members.any { it.text.any(::isArabicScript) }
                // Arabic reads right to left: the rightmost word is the first.
                val ordered = if (arabic) {
                    members.sortedWith(compareByDescending<Word> { it.box.right }.thenBy { it.box.top })
                } else {
                    members.sortedWith(compareBy<Word> { it.box.left }.thenBy { it.box.top })
                }
                val union = Rect(
                    ordered.minOf { it.box.left },
                    ordered.minOf { it.box.top },
                    ordered.maxOf { it.box.right },
                    ordered.maxOf { it.box.bottom },
                )
                OcrLine(
                    text = ordered.joinToString(" ") { it.text },
                    box = scaled(union, sx),
                    words = ordered.map { OcrWord(it.text, scaled(it.box, sx)) },
                )
            }

            if (lines.isEmpty()) return OcrResult("", emptyList(), "ar")
            return OcrResult(lines.joinToString("\n") { it.text }, lines, "ar")
        } finally {
            engine.clear()
        }
    }

    /** The one engine, initialized once with the bundled models. */
    private fun engine(): TessBaseAPI? = synchronized(this) {
        api?.let { return it }
        val dir = File(context.filesDir, "tessdata")
        if (!ensureModels(dir)) return null
        val created = runCatching {
            TessBaseAPI().apply {
                setVariable("user_defined_dpi", "300")
                setVariable("preserve_interword_spaces", "1")
                if (!init(dir.parentFile?.absolutePath ?: dir.absolutePath, LANGUAGES)) {
                    recycle()
                    throw IllegalStateException("Tesseract rejected the bundled models")
                }
            }
        }.getOrNull()
        api = created
        created
    }

    /** Copies the trained data out of assets on first use; cheap afterwards. */
    private fun ensureModels(dir: File): Boolean {
        if (dir.isDirectory && MODELS.all { File(dir, "$it.traineddata").length() > 0 }) return true
        dir.mkdirs()
        return runCatching {
            MODELS.all { model ->
                val target = File(dir, "$model.traineddata")
                if (target.length() > 0) return@all true
                context.assets.open("tessdata/$model.traineddata").use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
                target.length() > 0
            }
        }.getOrDefault(false)
    }

    private fun verticalOverlap(a: Rect, b: Rect): Int =
        minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)

    private fun scaled(rect: Rect, factor: Float): Rect = Rect(
        (rect.left * factor).roundToInt(),
        (rect.top * factor).roundToInt(),
        (rect.right * factor).roundToInt(),
        (rect.bottom * factor).roundToInt(),
    )

    companion object {
        private val MODELS = listOf("ara", "eng")
        private const val LANGUAGES = "ara+eng"

        /** Tesseract is accurate but slower than ML Kit; a big page is capped. */
        private const val TESS_MAX_DIM = 2600

        /** Below this the page is enlarged so the letters reach Tesseract's size. */
        private const val TESS_MIN_DIM = 1400

        /** Enlarging far past 3x only amplifies blur. */
        private const val MAX_UPSCALE = 3f

        /** How much two boxes must overlap vertically to count as one row. */
        private const val ROW_OVERLAP = 0.5f

        /** Word confidence (0-100) below which the read is not trusted. */
        private const val MIN_CONFIDENCE = 25f

        private val LEVEL_WORD = TessBaseAPI.PageIteratorLevel.RIL_WORD

        private fun isArabicScript(c: Char): Boolean = when (c) {
            in '\u0600'..'\u06FF', in '\u0750'..'\u077F', in '\u08A0'..'\u08FF',
            in '\uFB50'..'\uFDFF', in '\uFE70'..'\uFEFF' -> true
            else -> false
        }

        /**
         * Arabic-Indic numerals ("٢٥") are digits on the page but not ASCII
         * digits to a price parser. Normalize them, and the Arabic decimal
         * separators, so prices read the same as everywhere else.
         */
        fun normalizeDigits(text: String): String = buildString(text.length) {
            for (c in text) {
                when (c) {
                    in '\u0660'..'\u0669' -> append('0' + (c - '\u0660'))
                    in '\u06F0'..'\u06F9' -> append('0' + (c - '\u06F0'))
                    '\u066B' -> append('.') // Arabic decimal separator
                    '\u066C' -> append(',') // Arabic thousands separator
                    else -> append(c)
                }
            }
        }
    }
}
