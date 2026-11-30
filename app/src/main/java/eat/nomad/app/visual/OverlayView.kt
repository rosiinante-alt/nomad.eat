package eat.nomad.app.visual

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlinx.serialization.Serializable

/**
 * Renders a list of overlay pills (dish boxes) on top of the WebView.
 * Each pill shows the dish name and is positioned according to OCR coordinates.
 */
class OverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    @Serializable
    data class OverlayBox(
        val text: String,
        val x: Int,
        val y: Int,
        val w: Int,
        val h: Int,
    )

    private var boxes: List<OverlayBox> = emptyList()

    // Paint for the pill background
    private val pillPaint = Paint().apply {
        color = Color.parseColor("#1A1A1A") // dark charcoal
        alpha = 220 // semi-transparent
        style = Paint.Style.FILL
    }

    // Paint for the pill border
    private val borderPaint = Paint().apply {
        color = Color.parseColor("#FFD700") // gold
        alpha = 255
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    // Paint for the text
    private val textPaint = Paint().apply {
        color = Color.WHITE
        textSize = 12f
        textAlign = Paint.Align.CENTER
        isAntiAlias = true
        isFakeBoldText = true
    }

    // Paint for the background of text (for legibility)
    private val textBgPaint = Paint().apply {
        color = Color.parseColor("#1A1A1A")
        alpha = 240
        style = Paint.Style.FILL
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        for (box in boxes) {
            // Ensure box is within view bounds
            if (box.x < 0 || box.y < 0 || box.x + box.w > width || box.y + box.h > height) {
                continue
            }

            val rectF = RectF(
                box.x.toFloat(),
                box.y.toFloat(),
                (box.x + box.w).toFloat(),
                (box.y + box.h).toFloat()
            )

            // Draw the rounded pill background
            canvas.drawRoundRect(rectF, 8f, 8f, pillPaint)

            // Draw the border
            canvas.drawRoundRect(rectF, 8f, 8f, borderPaint)

            // Draw text in the center of the pill
            val textX = box.x + box.w / 2f
            val textY = box.y + box.h / 2f + (textPaint.descent() - textPaint.ascent()) / 4f

            // Split long text into multiple lines if needed
            val words = box.text.split(" ")
            val lines = mutableListOf<String>()
            var currentLine = ""

            for (word in words) {
                val testLine = if (currentLine.isEmpty()) word else "$currentLine $word"
                val textWidth = textPaint.measureText(testLine)

                if (textWidth > box.w - 8) {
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

            // If more than 2 lines, truncate with ellipsis
            if (lines.size > 2) {
                lines.clear()
                lines.add(box.text.take(20) + "...")
            }

            val lineHeight = textPaint.descent() - textPaint.ascent() + 4f
            val totalHeight = lineHeight * lines.size
            var lineY = textY - (totalHeight / 2f)

            for (line in lines) {
                lineY += lineHeight
                canvas.drawText(line, textX, lineY, textPaint)
            }
        }
    }

    /**
     * Update the boxes to display. Call this whenever a scan completes.
     */
    fun setBoxes(newBoxes: List<OverlayBox>) {
        boxes = newBoxes
        invalidate()
    }

    /**
     * Clear all boxes from the display.
     */
    fun clear() {
        boxes = emptyList()
        invalidate()
    }
}
