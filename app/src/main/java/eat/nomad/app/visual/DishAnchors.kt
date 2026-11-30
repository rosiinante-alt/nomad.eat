package eat.nomad.app.visual

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import eat.nomad.app.ai.DecodedDish
import eat.nomad.app.ocr.OcrLine
import eat.nomad.app.ocr.OcrResult

/**
 * Overlay ("layers") mode support: glue decoded dishes onto the original menu
 * photo so the UI can render translated pills in-place, styled to blend with
 * the printed menu.
 *
 * Design decision (deliberate difference from the Lovable/React proposal):
 *  - Coordinates come from ML Kit's per-line bounding boxes, NOT from the AI
 *    (the decoder sees text, never the image — asking a model for x/y would
 *    hallucinate and waste Nano tokens).
 *  - Colors are sampled client-side from the actual pixels (the "eye-dropper"
 *    idea), not requested from the model.
 */

/** Normalized rect (0..1 of the photo's width/height) where a dish lives. */
data class DishBox(val left: Float, val top: Float, val right: Float, val bottom: Float)

/**
 * Paint job sampled from the photo region behind a dish, so an overlay pill
 * matches the printed menu. ARGB ints — convert with Compose Color().
 * (CSS strings like "oklch(...)" are a web thing; on Android everything is ARGB.)
 */
data class StyleProfile(val background: Int, val ink: Int)

/** A decoded dish anchored to the photo: box == null means "couldn't locate". */
data class AnchoredDish(
    val dish: DecodedDish,
    val box: DishBox?,
    val style: StyleProfile?
)

/** Dominant-color eye-dropper over a bitmap region. */
object ColorSampler {

    /** background = most common color in the region; ink = most common color far from it. */
    fun sample(bitmap: Bitmap, region: Rect): StyleProfile {
        val l = region.left.coerceAtLeast(0)
        val t = region.top.coerceAtLeast(0)
        val r = region.right.coerceAtMost(bitmap.width)
        val b = region.bottom.coerceAtMost(bitmap.height)
        if (l >= r || t >= b) return StyleProfile(Color.parseColor("#FBF5E9"), Color.BLACK)

        // Quantize to 5-5-5 bits to merge dithering/noise into buckets.
        val counts = HashMap<Int, Int>()
        var total = 0
        var y = t
        while (y < b) {
            var x = l
            while (x < r) {
                val c = bitmap.getPixel(x, y)
                val key = ((Color.red(c) shr 3) shl 10) or
                          ((Color.green(c) shr 3) shl 5) or
                          (Color.blue(c) shr 3)
                counts[key] = (counts[key] ?: 0) + 1
                total++
                x += 2
            }
            y += 2
        }
        val bgKey = counts.maxByOrNull { it.value } ?: return StyleProfile(Color.WHITE, Color.BLACK)
        val minCount = maxOf(1, total / 100)
        val inkKey = counts.entries
            .filter { it.value >= minCount && it.key != bgKey.key }
            .maxByOrNull { (k, v) ->
                val d = colorDistance(k, bgKey.key)
                d.toLong() * v / 1000 // favor frequent colors that are far from bg
            }?.key ?: invert(bgKey.key)
        return StyleProfile(unpack(bgKey.key), unpack(inkKey))
    }

    private fun colorDistance(a: Int, b: Int): Int {
        val dr = ((a shr 10) and 31) - ((b shr 10) and 31)
        val dg = ((a shr 5) and 31) - ((b shr 5) and 31)
        val db = (a and 31) - (b and 31)
        return dr * dr + dg * dg + db * db
    }

    private fun unpack(key: Int) = Color.rgb(
        ((key shr 10) and 31) shl 3 or 4,
        ((key shr 5) and 31) shl 3 or 4,
        (key and 31) shl 3 or 4
    )

    private fun invert(key: Int) = Color.rgb(
        255 - (((key shr 10) and 31) shl 3),
        255 - (((key shr 5) and 31) shl 3),
        255 - ((key and 31) shl 3)
    )
}

/** Matches each dish's printed name to OCR line boxes and samples its colors. */
class MenuAnchorer {

    /** Android diagnostics are enabled in-app and disabled by JVM replay tests. */
    var loggingEnabled = true

    private fun log(message: String) {
        if (loggingEnabled) runCatching { android.util.Log.d("MenuAnchorer", message) }
    }

    /**
     * Public hooks for pipelines (the WebView bridge) that match one name at a
     * time instead of anchoring a whole decoded menu in one pass.
     */
    fun match(localName: String, ocr: OcrResult, taken: Set<Int>): List<Int>? =
        matchLines(localName, ocr.lines, taken).ifEmpty { null }

    /** Match a decoded name to individual OCR word boxes, preserving its exact printed extent. */
    fun matchWords(localName: String, ocr: OcrResult): Rect? {
        val target = normalize(localName)
        if (target.isEmpty()) return null
        // Never cross OCR line boundaries: adjacent menu rows are separate
        // printed entries even when their bounding boxes overlap horizontally.
        var best: List<android.graphics.Rect> = emptyList()
        var bestScore = 0f
        for (line in ocr.lines) {
            val words = line.words.filter { normalize(it.text).isNotEmpty() }.sortedBy { it.box.left }
            for (start in words.indices) {
                var joined = ""
                for (end in start until minOf(words.size, start + 10)) {
                    joined += normalize(words[end].text)
                    if (target.contains(joined) && joined.length >= 3) {
                        val score = joined.length.toFloat() / target.length
                        if (score > bestScore) {
                            bestScore = score
                            best = words.subList(start, end + 1).map { it.box }
                        }
                    }
                    if (!target.contains(joined) && !joined.contains(target)) break
                }
            }
        }
        if (best.isEmpty()) return null
        return Rect(best.minOf { it.left }, best.minOf { it.top },
            best.maxOf { it.right }, best.maxOf { it.bottom })
    }

    fun sampleStyle(bitmap: Bitmap, region: Rect): StyleProfile = ColorSampler.sample(bitmap, inflate(region, bitmap))

    fun anchor(bitmap: Bitmap, ocr: OcrResult, dishes: List<DecodedDish>): List<AnchoredDish> {
        val taken = HashSet<Int>()
        return dishes.map { dish ->
            val hits = matchLines(dish.localName, ocr.lines, taken)
            if (hits.isEmpty()) return@map AnchoredDish(dish, box = null, style = null)
            hits.forEach { taken += it }
            val union = Rect(
                hits.minOf { ocr.lines[it].box.left },
                hits.minOf { ocr.lines[it].box.top },
                hits.maxOf { ocr.lines[it].box.right },
                hits.maxOf { ocr.lines[it].box.bottom }
            )
            val box = DishBox(
                union.left / bitmap.width.toFloat(),
                union.top / bitmap.height.toFloat(),
                union.right / bitmap.width.toFloat(),
                union.bottom / bitmap.height.toFloat()
            )
            AnchoredDish(dish, box, ColorSampler.sample(bitmap, inflate(union, bitmap)))
        }
    }

    private fun inflate(r: Rect, bitmap: Bitmap): Rect = Rect(
        (r.left - r.width() * 0.15f).toInt().coerceAtLeast(0),
        (r.top - r.height() * 0.6f).toInt().coerceAtLeast(0),
        (r.right + r.width() * 0.15f).toInt().coerceAtMost(bitmap.width),
        (r.bottom + r.height() * 0.6f).toInt().coerceAtMost(bitmap.height)
    )

    /** Exact/substring match first, then char-set similarity as fallback. */
    private fun matchLines(localName: String, lines: List<OcrLine>, taken: Set<Int>): List<Int> {
        val needle = normalize(localName)
        if (needle.isEmpty()) {
            log("matchLines: empty needle after normalize('$localName')")
            return emptyList()
        }
        val exact = lines.indices.filter { i ->
            i !in taken && normalize(lines[i].text).contains(needle)
        }
        if (exact.isNotEmpty()) {
            log("matchLines: exact match for '$localName' (needle='$needle') -> line ${exact.minBy { lines[it].text.length }}")
            return listOf(exact.minBy { lines[it].text.length })
        }

        val candidates = lines.indices.filter { i -> i !in taken }
        val fuzzyScores = candidates.associate { i ->
            val score = similarity(normalize(lines[i].text), needle)
            i to score
        }
        log("matchLines: no exact match for '$localName' (needle='$needle')")
        log("  checking ${candidates.size} available lines for fuzzy match (threshold=0.55):")
        fuzzyScores.forEach { (i, score) ->
            if (score >= 0.55f) {
                log("    line $i: score=${"%.2f".format(score)} text='${lines[i].text}'")
            }
        }

        val fuzzy = fuzzyScores.filter { it.value >= 0.55f }
            .toList()
            .sortedByDescending { it.second }
            .map { it.first }
        if (fuzzy.isNotEmpty()) {
            log("  -> matched line ${fuzzy.first()} with score=${"%.2f".format(fuzzyScores[fuzzy.first()]!!)}")
            return fuzzy.take(1)
        }
        log("  -> NO MATCH (best score: ${"%.2f".format(fuzzyScores.values.maxOrNull() ?: 0f)})")
        return emptyList()
    }

    private fun normalize(s: String) = s.replace(Regex("[\\s\\p{Punct}]"), "").lowercase()

    /** Cheap Jaccard over character bigrams — good enough to re-find printed names. */
    private fun similarity(a: String, b: String): Float {
        if (a.isEmpty() || b.isEmpty()) return 0f
        if (a == b) return 1f
        if (a.contains(b) || b.contains(a)) return 0.9f
        val ba = a.zipWithNext { x, y -> "$x$y" }.toSet()
        val bb = b.zipWithNext { x, y -> "$x$y" }.toSet()
        if (ba.isEmpty() || bb.isEmpty()) return if (a.first() == b.first()) 0.5f else 0f
        return ba.intersect(bb).size.toFloat() / ba.union(bb).size
    }
}
