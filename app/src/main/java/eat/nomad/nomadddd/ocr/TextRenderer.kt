package eat.nomad.nomadddd.ocr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import kotlin.math.max
import kotlin.math.min

/**
 * Renders translated English text into erased text boxes, matching the original
 * style (font size, color, rotation, alignment).
 *
 * This pairs with TextEraser: after the original text is erased and replaced with
 * paper color, TextRenderer draws the English translation at the same box location
 * with similar visual weight.
 */
class TextRenderer {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    /**
     * Rendered text with metadata for position and style.
     */
    data class RenderedText(
        val text: String,
        val box: Rect,
        val color: Int,
        val sizePixels: Float = 16f,
        val rotation: Int = 0, // 0, 90, 180, 270 degrees
        val isBold: Boolean = false,
    )

    /**
     * Renders a single piece of translated text into the erased box.
     * The text is drawn to fit the box, centered and auto-sized if needed.
     *
     * @param bitmap the photo (modified in-place)
     * @param renderedText metadata for position, color, and size
     * @return the modified bitmap
     */
    fun render(bitmap: Bitmap, renderedText: RenderedText): Bitmap {
        val canvas = Canvas(bitmap)
        drawTextInBox(canvas, bitmap, renderedText)
        return bitmap
    }

    /**
     * Renders multiple translations at once (batch mode).
     * Each entry is drawn in its own box with its own style.
     *
     * @param bitmap the photo (modified in-place)
     * @param textList list of translated texts to render
     * @return the modified bitmap
     */
    fun renderAll(bitmap: Bitmap, textList: List<RenderedText>): Bitmap {
        val canvas = Canvas(bitmap)
        for (text in textList) {
            drawTextInBox(canvas, bitmap, text)
        }
        return bitmap
    }

    /**
     * Core text draw: render a single string into a box with rotation and auto-sizing.
     */
    private fun drawTextInBox(
        canvas: Canvas,
        bitmap: Bitmap,
        rendered: RenderedText,
    ) {
        val box = rendered.box
        if (box.width() <= 0 || box.height() <= 0) return

        // Set up paint for the text
        paint.color = rendered.color
        paint.textSize = rendered.sizePixels
        paint.typeface = if (rendered.isBold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        paint.alpha = 255
        paint.shader = null

        val text = rendered.text.trim()
        if (text.isEmpty()) return

        // If rotation is needed, save canvas state and rotate
        if (rendered.rotation != 0) {
            canvas.save()
            val cx = box.centerX().toFloat()
            val cy = box.centerY().toFloat()
            canvas.rotate(rendered.rotation.toFloat(), cx, cy)
        }

        // Auto-fit text size if it doesn't fit in the box
        val finalTextSize = calculateFittingSize(paint, text, box)
        paint.textSize = finalTextSize

        // Calculate centered position within the box
        val textX = box.centerX().toFloat()
        val textY = box.centerY().toFloat() - (paint.descent() + paint.ascent()) / 2f

        // If the text is long, split into multiple lines
        val lines = splitTextToFitWidth(paint, text, box.width())
        if (lines.size <= 2) {
            // Fits in a couple of lines; draw centered
            drawMultilineText(canvas, paint, lines, textX, textY, box)
        } else {
            // Too many lines; draw single line centered (truncated if needed)
            canvas.drawText(text.take(20), textX, textY, paint)
        }

        if (rendered.rotation != 0) {
            canvas.restore()
        }
    }

    /**
     * Calculates a font size that fits the text within the box width.
     */
    private fun calculateFittingSize(paint: Paint, text: String, box: Rect): Float {
        val maxWidth = box.width() - 4 // 2px margin on each side
        val maxHeight = box.height() - 4

        var size = paint.textSize
        var iterations = 0
        val maxIterations = 10

        // Binary search for a size that fits
        var low = 8f
        var high = 48f

        while (iterations < maxIterations && high - low > 0.5f) {
            paint.textSize = (low + high) / 2f
            val textWidth = paint.measureText(text)
            val textHeight = paint.descent() - paint.ascent()

            when {
                textWidth > maxWidth || textHeight > maxHeight -> high = (low + high) / 2f
                else -> low = (low + high) / 2f
            }
            iterations++
        }

        return (low + high) / 2f
    }

    /**
     * Splits text into lines that fit within the box width.
     */
    private fun splitTextToFitWidth(paint: Paint, text: String, maxWidth: Int): List<String> {
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var currentLine = ""

        for (word in words) {
            val testLine = if (currentLine.isEmpty()) word else "$currentLine $word"
            val lineWidth = paint.measureText(testLine).toInt()

            if (lineWidth > maxWidth - 4) {
                if (currentLine.isNotEmpty()) {
                    lines.add(currentLine)
                }
                currentLine = word
            } else {
                currentLine = testLine
            }
        }

        if (currentLine.isNotEmpty()) {
            lines.add(currentLine)
        }

        return lines
    }

    /**
     * Draws multiple lines of text, vertically centered in the box.
     */
    private fun drawMultilineText(
        canvas: Canvas,
        paint: Paint,
        lines: List<String>,
        centerX: Float,
        centerY: Float,
        box: Rect,
    ) {
        val lineHeight = paint.descent() - paint.ascent() + 2f
        val totalHeight = lineHeight * lines.size
        var y = centerY - (totalHeight / 2f)

        for (line in lines) {
            y += lineHeight
            canvas.drawText(line, centerX, y, paint)
        }
    }

    /**
     * Estimates the original text size from a bounding box.
     * This is used to match the size of the original text as closely as possible.
     *
     * Heuristic: a typical character occupies roughly height * 0.6 width, and
     * the box margins are ~10% of the box height.
     */
    fun estimateOriginalSize(box: Rect): Float {
        // Simple heuristic: 60% of box height is a reasonable text size
        val estimatedSize = box.height() * 0.65f
        return estimatedSize.coerceIn(8f, 48f)
    }
}
