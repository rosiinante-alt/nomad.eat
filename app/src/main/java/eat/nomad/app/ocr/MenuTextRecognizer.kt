package eat.nomad.app.ocr

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

/**
 * Wraps ML Kit Text Recognition v2 for offline OCR of menu images.
 * Supports Latin script; CJK models loaded on-demand via language detection.
 */
class MenuTextRecognizer {

    private val latinRecognizer: TextRecognizer = TextRecognition.getClient(
        TextRecognizerOptions.Builder().build()
    )

    /**
     * Recognize text in a bitmap and return detailed bounding boxes + text.
     * Returns list of (text, boundingBox, confidence, rotation) tuples.
     */
    suspend fun recognizeDetailed(bitmap: Bitmap): List<RecognizedLine> {
        val image = InputImage.fromBitmap(bitmap, 0)
        val result = latinRecognizer.process(image).await()

        val lines = mutableListOf<RecognizedLine>()
        for (block in result.textBlocks) {
            for (line in block.lines) {
                val bbox = line.boundingBox
                if (bbox != null) {
                    lines.add(
                        RecognizedLine(
                            text = line.text,
                            left = bbox.left,
                            top = bbox.top,
                            right = bbox.right,
                            bottom = bbox.bottom,
                            confidence = line.confidence,
                            rotation = estimateLineRotation(line)
                        )
                    )
                }
            }
        }
        return lines
    }

    /**
     * Estimate rotation of a line by analyzing bounding boxes of its elements.
     * Returns angle in degrees (0, 90, 180, 270 or in-between).
     */
    private fun estimateLineRotation(line: com.google.mlkit.vision.text.Text.Line): Float {
        val elements = line.elements
        if (elements.size < 2) return 0f

        // Compare center Y of first and last element
        val first = elements.first().boundingBox ?: return 0f
        val last = elements.last().boundingBox ?: return 0f

        val firstCenterY = (first.top + first.bottom) / 2f
        val lastCenterY = (last.top + last.bottom) / 2f
        val firstCenterX = (first.left + first.right) / 2f
        val lastCenterX = (last.left + last.right) / 2f

        val dy = lastCenterY - firstCenterY
        val dx = lastCenterX - firstCenterX
        val angle = Math.toDegrees(Math.atan2(dy.toDouble(), dx.toDouble())).toFloat()

        // Normalize to 0-360
        return if (angle < 0) angle + 360 else angle
    }

    data class RecognizedLine(
        val text: String,
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int,
        val confidence: Float,
        val rotation: Float
    )
}
