package eat.nomad.nomadddd.ocr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Rect
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Erases text from a bitmap in a specific box and fills it with the sampled
 * paper color, using soft feathering at the edges to avoid visible rectangles.
 *
 * The approach:
 * 1. Sample the paper color from edges of the text box (adaptive: lightness-weighted)
 * 2. For textured backgrounds: use multiple samples around the box to blend
 * 3. Paint the box with radial feathering to blend hard edges
 * 4. Handle vertical text (rotation) by detecting aspect ratio anomalies
 *
 * Note: Real inpainting (like Circle to Search) uses neural networks.
 * This sampled-fill approach works best on solid paper; textured backgrounds
 * may show faint rectangles on iteration.
 */
class TextEraser {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    data class TextBox(
        val rect: Rect,
        val rotation: Int = 0, // 0, 90, 180, 270 degrees
    )

    /**
     * Erases text in the given box by filling it with a sampled paper color.
     *
     * @param bitmap the photo to modify (modified in-place)
     * @param box the bounding box of the text to erase
     * @param featherRadius how many pixels to blend at the edges (default 8)
     * @return the modified bitmap
     */
    fun erase(
        bitmap: Bitmap,
        box: Rect,
        featherRadius: Int = 8,
    ): Bitmap {
        if (box.width() <= 0 || box.height() <= 0) return bitmap

        // Detect if this text is likely vertical by aspect ratio
        val isVertical = box.height() > box.width() * 2.5

        // Sample paper color: use adaptive sampling that blends around all edges
        // for textured paper, then blend into the center
        val paperColor = samplePaperColorAdaptive(bitmap, box, featherRadius)
        val canvas = Canvas(bitmap)

        // Core erase: solid fill with soft feathered edges
        eraseSolid(canvas, bitmap, box, paperColor, featherRadius)

        // If text was detected as vertical, also apply a secondary blend pass
        // to handle reading-direction artifacts
        if (isVertical) {
            eraseVerticalArtifacts(canvas, bitmap, box, paperColor, featherRadius / 2)
        }

        return bitmap
    }

    /**
     * Primary erase: solid fill with radial gradient feathering.
     */
    private fun eraseSolid(
        canvas: Canvas,
        bitmap: Bitmap,
        box: Rect,
        paperColor: Int,
        featherRadius: Int,
    ) {
        val cx = box.centerX().toFloat()
        val cy = box.centerY().toFloat()

        // For rectangular text, use a tighter box feather (not circular).
        // We draw the rectangle with soft edges by layering a gradient stroke.
        val expandedBox = Rect(
            max(0, box.left - featherRadius),
            max(0, box.top - featherRadius),
            min(bitmap.width, box.right + featherRadius),
            min(bitmap.height, box.bottom + featherRadius),
        )

        // Solid fill the core (fully expanded box, full opacity)
        paint.shader = null
        paint.color = paperColor
        paint.alpha = 255
        canvas.drawRect(expandedBox, paint)

        // Soft edges: draw 4 rectangles (top, bottom, left, right) with gradient
        // to feather the already-drawn rectangle
        val edge = featherRadius.toFloat()

        // Top edge gradient (downward, fades out upward)
        val topGradient = android.graphics.LinearGradient(
            expandedBox.left.toFloat(), expandedBox.top.toFloat(),
            expandedBox.left.toFloat(), (expandedBox.top - featherRadius).toFloat(),
            intArrayOf(paperColor, 0x00FFFFFF),
            floatArrayOf(0.3f, 1f),
            android.graphics.Shader.TileMode.CLAMP,
        )
        paint.shader = topGradient
        paint.alpha = 255
        canvas.drawRect(
            expandedBox.left.toFloat(), (expandedBox.top - featherRadius).toFloat(),
            expandedBox.right.toFloat(), expandedBox.top.toFloat(), paint
        )

        // Bottom edge gradient
        val botGradient = android.graphics.LinearGradient(
            expandedBox.left.toFloat(), expandedBox.bottom.toFloat(),
            expandedBox.left.toFloat(), (expandedBox.bottom + featherRadius).toFloat(),
            intArrayOf(paperColor, 0x00FFFFFF),
            floatArrayOf(0.3f, 1f),
            android.graphics.Shader.TileMode.CLAMP,
        )
        paint.shader = botGradient
        canvas.drawRect(
            expandedBox.left.toFloat(), expandedBox.bottom.toFloat(),
            expandedBox.right.toFloat(), (expandedBox.bottom + featherRadius).toFloat(), paint
        )

        // Left edge gradient
        val leftGradient = android.graphics.LinearGradient(
            expandedBox.left.toFloat(), expandedBox.top.toFloat(),
            (expandedBox.left - featherRadius).toFloat(), expandedBox.top.toFloat(),
            intArrayOf(paperColor, 0x00FFFFFF),
            floatArrayOf(0.3f, 1f),
            android.graphics.Shader.TileMode.CLAMP,
        )
        paint.shader = leftGradient
        canvas.drawRect(
            (expandedBox.left - featherRadius).toFloat(), expandedBox.top.toFloat(),
            expandedBox.left.toFloat(), expandedBox.bottom.toFloat(), paint
        )

        // Right edge gradient
        val rightGradient = android.graphics.LinearGradient(
            expandedBox.right.toFloat(), expandedBox.top.toFloat(),
            (expandedBox.right + featherRadius).toFloat(), expandedBox.top.toFloat(),
            intArrayOf(paperColor, 0x00FFFFFF),
            floatArrayOf(0.3f, 1f),
            android.graphics.Shader.TileMode.CLAMP,
        )
        paint.shader = rightGradient
        canvas.drawRect(
            expandedBox.right.toFloat(), expandedBox.top.toFloat(),
            (expandedBox.right + featherRadius).toFloat(), expandedBox.bottom.toFloat(), paint
        )
    }

    /**
     * Secondary pass for vertical text: blend along the reading direction
     * to reduce artifacts from vertical stroke orientation.
     */
    private fun eraseVerticalArtifacts(
        canvas: Canvas,
        bitmap: Bitmap,
        box: Rect,
        paperColor: Int,
        blendRadius: Int,
    ) {
        if (blendRadius < 2) return

        // Apply a vertical-only gradient at the top and bottom of the vertical text
        val gradientHeight = blendRadius.toFloat()

        // Top blend (vertical text starts here; fade in from above)
        val topBlend = android.graphics.LinearGradient(
            box.left.toFloat(), box.top.toFloat(),
            box.left.toFloat(), (box.top - blendRadius).toFloat(),
            intArrayOf(paperColor, 0x00FFFFFF),
            floatArrayOf(0.2f, 1f),
            android.graphics.Shader.TileMode.CLAMP,
        )
        paint.shader = topBlend
        paint.alpha = 200
        canvas.drawRect(
            box.left.toFloat(), (box.top - blendRadius).toFloat(),
            box.right.toFloat(), box.top.toFloat(), paint
        )

        // Bottom blend (vertical text ends here; fade out below)
        val botBlend = android.graphics.LinearGradient(
            box.left.toFloat(), box.bottom.toFloat(),
            box.left.toFloat(), (box.bottom + blendRadius).toFloat(),
            intArrayOf(paperColor, 0x00FFFFFF),
            floatArrayOf(0.2f, 1f),
            android.graphics.Shader.TileMode.CLAMP,
        )
        paint.shader = botBlend
        paint.alpha = 200
        canvas.drawRect(
            box.left.toFloat(), box.bottom.toFloat(),
            box.right.toFloat(), (box.bottom + blendRadius).toFloat(), paint
        )
    }

    /**
     * Samples the paper color using adaptive multi-point sampling.
     * For textured paper, we sample around the margins and blend them.
     */
    private fun samplePaperColorAdaptive(bitmap: Bitmap, box: Rect, margin: Int = 10): Int {
        // Sample from 4 corners outside the text box
        val corners = listOf(
            // Top-left margin
            Rect(
                max(0, box.left - margin),
                max(0, box.top - margin),
                max(0, box.left),
                max(0, box.top),
            ),
            // Top-right margin
            Rect(
                min(bitmap.width, box.right),
                max(0, box.top - margin),
                min(bitmap.width, box.right + margin),
                max(0, box.top),
            ),
            // Bottom-left margin
            Rect(
                max(0, box.left - margin),
                min(bitmap.height, box.bottom),
                max(0, box.left),
                min(bitmap.height, box.bottom + margin),
            ),
            // Bottom-right margin
            Rect(
                min(bitmap.width, box.right),
                min(bitmap.height, box.bottom),
                min(bitmap.width, box.right + margin),
                min(bitmap.height, box.bottom + margin),
            ),
        )

        val cornerColors = corners
            .filter { it.width() > 0 && it.height() > 0 }
            .map { sampleBoxColor(bitmap, it) }

        // Blend all corners; use weighted average favoring lighter colors
        // (paper is usually lighter than ink)
        return if (cornerColors.isNotEmpty()) {
            blendColors(cornerColors)
        } else {
            0xFFFFFFFF.toInt() // fallback to white
        }
    }

    /**
     * Samples the average color in a box, skipping very dark pixels (ink).
     */
    private fun sampleBoxColor(bitmap: Bitmap, box: Rect): Int {
        var r = 0L
        var g = 0L
        var b = 0L
        var count = 0

        for (y in box.top until box.bottom step 2) {
            for (x in box.left until box.right step 2) {
                val pixel = bitmap.getPixel(x, y)
                val pi_r = (pixel shr 16) and 0xFF
                val pi_g = (pixel shr 8) and 0xFF
                val pi_b = pixel and 0xFF

                // Skip very dark pixels (likely ink shadows)
                val lum = (pi_r * 299 + pi_g * 587 + pi_b * 114) / 1000
                if (lum > 50) { // only sample lighter pixels
                    r += pi_r
                    g += pi_g
                    b += pi_b
                    count++
                }
            }
        }

        return if (count > 0) {
            val avgR = (r / count).toInt()
            val avgG = (g / count).toInt()
            val avgB = (b / count).toInt()
            (0xFF shl 24) or (avgR shl 16) or (avgG shl 8) or avgB
        } else {
            0xFFFFFFFF.toInt() // fallback to white
        }
    }

    /**
     * Blends a list of colors using a weighted average.
     * Favors lighter colors (paper) over darker (shadows/noise).
     */
    private fun blendColors(colors: List<Int>): Int {
        if (colors.isEmpty()) return 0xFFFFFFFF.toInt()
        if (colors.size == 1) return colors[0]

        var totalR = 0.0
        var totalG = 0.0
        var totalB = 0.0
        var totalWeight = 0.0

        for (color in colors) {
            val r = (color shr 16) and 0xFF
            val g = (color shr 8) and 0xFF
            val b = color and 0xFF

            // Weight by lightness: lighter pixels get higher weight
            val lum = (r * 299 + g * 587 + b * 114) / 1000.0
            val weight = 0.3 + (lum / 255.0) * 0.7 // range [0.3, 1.0]

            totalR += r * weight
            totalG += g * weight
            totalB += b * weight
            totalWeight += weight
        }

        val avgR = (totalR / totalWeight).toInt().coerceIn(0, 255)
        val avgG = (totalG / totalWeight).toInt().coerceIn(0, 255)
        val avgB = (totalB / totalWeight).toInt().coerceIn(0, 255)

        return (0xFF shl 24) or (avgR shl 16) or (avgG shl 8) or avgB
    }
}
