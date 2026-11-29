package eat.nomad.app.ocr

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

/**
 * 100% on-device OCR (ML Kit Text Recognition v2). No network, works in
 * airplane mode. Script-specific recognizers are bundled per language.
 *
 * Output feeds MenuDecoder.decode(ocrText, ...).
 */
class MenuTextRecognizer {

    private val latin by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    private val japanese by lazy { TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build()) }
    private val korean by lazy { TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build()) }
    private val chinese by lazy { TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build()) }

    /** BCP-47 prefix -> recognizer. Latin script covers en/es/fr/it/etc. */
    private fun recognizerFor(languageCode: String): TextRecognizer = when (languageCode.take(2)) {
        "ja" -> japanese
        "ko" -> korean
        "zh" -> chinese
        else -> latin
    }

    /** Runs OCR and returns the recognized text, line by line. */
    suspend fun recognize(bitmap: Bitmap, languageCode: String): String =
        recognizeDetailed(bitmap, languageCode).text

    /**
     * Full OCR: text plus the exact pixel bounding box of every line.
     * These boxes are the ground truth for overlay (layers) mode — the AI
     * never guesses coordinates; MenuAnchorer matches dishes to lines.
     */
    suspend fun recognizeDetailed(bitmap: Bitmap, languageCode: String): OcrResult {
        val image = InputImage.fromBitmap(bitmap, 0)
        val text = recognizerFor(languageCode).process(image).await()
        val lines = text.textBlocks.flatMap { block ->
            block.lines.mapNotNull { line ->
                val box = line.boundingBox ?: Rect()
                val words = line.elements.mapNotNull { element ->
                    element.text.trim().takeIf { it.isNotEmpty() }
                        ?.let { OcrWord(it, element.boundingBox ?: Rect()) }
                }
                line.text.takeIf { it.isNotBlank() }?.let { OcrLine(it, box, words) }
            }
        }
        return OcrResult(text.text, lines, languageCode)
    }

    fun close() {
        listOf(latin, japanese, korean, chinese).forEach { runCatching { it.close() } }
    }
}

/** One recognized line with its pixel rect on the source photo. */
data class OcrLine(val text: String, val box: Rect, val words: List<OcrWord> = emptyList())

/**
 * One recognized word with its own pixel rect.
 *
 * Words are what make a menu readable: the dish name sits in one column and
 * its price in another, and only the word boxes say which name belongs to
 * which price.
 */
data class OcrWord(val text: String, val box: Rect)

/** OCR output: full text (for the decoder prompt) + per-line geometry (for overlays). */
data class OcrResult(val text: String, val lines: List<OcrLine>, val script: String = "en")
