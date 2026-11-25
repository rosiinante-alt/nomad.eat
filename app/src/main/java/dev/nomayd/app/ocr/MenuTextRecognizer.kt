package dev.nomayd.app.ocr

import android.graphics.Bitmap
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
    suspend fun recognize(bitmap: Bitmap, languageCode: String): String {
        val image = InputImage.fromBitmap(bitmap, 0)
        val text = recognizerFor(languageCode).process(image).await()
        return text.text
    }

    fun close() {
        listOf(latin, japanese, korean, chinese).forEach { runCatching { it.close() } }
    }
}
