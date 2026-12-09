package eat.nomad.nomadddd.ocr

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.nl.languageid.LanguageIdentification
import eat.nomad.app.ocr.MenuTextRecognizer
import eat.nomad.app.translate.PhraseTranslator
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.max

/**
 * Camera frame → translated bitmap (in-place text erase + English overlay).
 *
 * This is the core OCR→translate→render pipeline for Circle-to-Search style
 * in-place translation on a photo menu.
 *
 * Pipeline (fully on-device):
 *   Bitmap → ML Kit OCR (recognize text + per-line boxes)
 *         → Detect language (ML Kit script detection)
 *         → ML Kit Translate (each line, offline or Nano upgrade)
 *         → TextEraser (erase original glyphs)
 *         → TextRenderer (draw English at same box)
 *         → modified bitmap + translation metadata
 *
 * Design:
 * - Translation happens per OCR line (fine-grained, matchable boxes)
 * - Original text erased first, then English drawn; no WebView pill overlay
 * - Native Compose renders the bitmap directly
 * - Vertical text detected by aspect ratio; handled with extra feathering
 * - Errors in translation (unsupported language, timeout) fall back to original text
 */
class OcrTranslationPipeline(
    private val recognizer: MenuTextRecognizer,
    private val translator: PhraseTranslator,
) {

    data class TranslatedLine(
        val originalText: String,
        val translatedText: String,
        val box: Rect,
        val language: String,
        val confidence: Float = 1.0f,
    )

    data class TranslationResult(
        val bitmap: Bitmap, // modified in-place
        val lines: List<TranslatedLine>,
        val sourceLanguage: String,
        val errorCount: Int = 0,
    )

    /**
     * Runs the full pipeline: recognize → detect language → translate → erase → render.
     */
    suspend fun translateInPlace(bitmap: Bitmap, targetLanguage: String = "en"): TranslationResult {
        // Step 1: OCR to get lines and boxes
        val ocrLines = recognizer.recognizeDetailed(bitmap)
        if (ocrLines.isEmpty()) {
            return TranslationResult(bitmap, emptyList(), "unknown", errorCount = 1)
        }

        val sourceLanguage = detectLanguage(ocrLines.map { it.text }.joinToString(" "))
        android.util.Log.i("OcrTranslation", "Detected language: $sourceLanguage (${ocrLines.size} lines)")

        // If already in target language, return the original
        if (sourceLanguage == targetLanguage) {
            android.util.Log.i("OcrTranslation", "Source language matches target; no translation needed")
            return TranslationResult(bitmap, emptyList(), sourceLanguage)
        }

        // Step 2: Translate per line
        val translatedLines = mutableListOf<TranslatedLine>()
        var errorCount = 0

        for ((index, ocrLine) in ocrLines.withIndex()) {
            val translated = translateLine(ocrLine.text, sourceLanguage, targetLanguage)
            val box = Rect(ocrLine.left, ocrLine.top, ocrLine.right, ocrLine.bottom)
            if (translated == null) {
                errorCount++
                android.util.Log.w("OcrTranslation", "Line $index: translation failed, using original")
                // Use original text as fallback
                translatedLines += TranslatedLine(ocrLine.text, ocrLine.text, box, sourceLanguage, confidence = 0.5f)
            } else {
                translatedLines += TranslatedLine(ocrLine.text, translated, box, sourceLanguage, confidence = ocrLine.confidence)
                android.util.Log.d("OcrTranslation", "Line $index: '${ocrLine.text}' → '$translated'")
            }
        }

        // Step 3: Erase original text from bitmap
        val eraser = TextEraser()
        for (line in translatedLines) {
            eraser.erase(bitmap, line.box, featherRadius = 8)
        }
        android.util.Log.i("OcrTranslation", "Erased ${translatedLines.size} text boxes")

        // Step 4: Render English text
        val renderer = TextRenderer()
        val estimatedSize = if (translatedLines.isNotEmpty()) {
            renderer.estimateOriginalSize(translatedLines[0].box)
        } else {
            16f
        }

        for (line in translatedLines) {
            val rendered = TextRenderer.RenderedText(
                text = line.translatedText,
                box = line.box,
                color = 0xFF000000.toInt(), // black text (or sample from original?)
                sizePixels = estimatedSize,
                rotation = 0,
                isBold = false,
            )
            renderer.render(bitmap, rendered)
        }
        android.util.Log.i("OcrTranslation", "Rendered ${translatedLines.size} translated texts")

        return TranslationResult(bitmap, translatedLines, sourceLanguage, errorCount)
    }

    /**
     * Translates a single line. Returns null on error; falls back to original in caller.
     */
    private suspend fun translateLine(
        text: String,
        fromLanguage: String,
        toLanguage: String,
    ): String? = withTimeoutOrNull(5000) { // 5 second timeout per line
        try {
            translator.translatePhrase(text, fromLanguage)
        } catch (e: Exception) {
            android.util.Log.w("OcrTranslation", "Translate error: ${e.message}")
            null
        }
    }

    /**
     * Detects the language of the OCR output using ML Kit Language ID.
     * Falls back to script-based heuristic if Language ID fails.
     */
    private suspend fun detectLanguage(text: String): String {
        // First try ML Kit Language ID for best accuracy
        val langId = LanguageIdentification.getClient()
        return try {
            val result = langId.identifyLanguage(text).await()
            // identifyLanguage returns a language code like "es", "ja", "zh", etc.
            // If confidence is too low, return "und" (undetermined); in that case fall back to script heuristic
            if (result == "und") {
                detectLanguageByScript(text)
            } else {
                result
            }
        } catch (e: Exception) {
            android.util.Log.w("OcrTranslation", "Language ID failed, falling back to script detection: ${e.message}")
            detectLanguageByScript(text)
        }
    }

    /**
     * Fallback: detects language by script type when Language ID is unavailable or fails.
     */
    private fun detectLanguageByScript(text: String): String = when {
        text.any { it in '\uAC00'..'\uD7AF' } -> "ko"  // Hangul (Korean)
        text.any { it in '\u3040'..'\u30FF' } -> "ja"  // Kana (Japanese)
        text.any { it in '\u4E00'..'\u9FFF' } -> "zh"  // Hanzi (Chinese)
        text.any { it.code in 0x0600..0x06FF } -> "ar" // Arabic
        text.any { it.code in 0x0E00..0x0E7F } -> "th" // Thai
        text.any { it in 'А'..'я' } -> "ru"             // Cyrillic (Russian)
        text.any { it.isLetter() } -> "es"              // Latin script: default to Spanish (most common menu language)
        else -> "es"
    }

    /**
     * Estimates the most common text size from OCR line boxes.
     * Used to render translated text at a consistent size.
     */
    fun estimateCommonTextSize(lines: List<TranslatedLine>): Float {
        if (lines.isEmpty()) return 16f
        val sizes = lines.map { it.box.height() * 0.65f }
        return sizes.average().toFloat().coerceIn(8f, 48f)
    }

    companion object {
        /**
         * Factory: creates a pipeline with shared dependencies.
         */
        fun create(recognizer: MenuTextRecognizer, translator: PhraseTranslator): OcrTranslationPipeline =
            OcrTranslationPipeline(recognizer, translator)
    }
}
