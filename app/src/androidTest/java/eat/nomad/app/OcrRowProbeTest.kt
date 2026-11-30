package eat.nomad.app

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eat.nomad.app.ocr.MenuTextRecognizer
import eat.nomad.app.ocr.OcrLine
import eat.nomad.app.ocr.OcrWord
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs
import kotlin.math.max

/**
 * Rebuilds horizontal text rows out of character boxes. A dense menu is
 * sometimes read as vertical columns (a column of first characters becomes
 * one tall line); spreading that line's characters back over its own box and
 * clustering them by their centre line puts the rows back in reading order.
 * This probe prints the rebuilt rows so the fix can be judged without a full
 * scan.
 */
@RunWith(AndroidJUnit4::class)
class OcrRowProbeTest {

    @Test
    fun rebuildsRows() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val args = InstrumentationRegistry.getArguments()
        val name = args.getString("menu") ?: "hd-sichuan.png"
        val lang = args.getString("lang") ?: "zh"
        val src = BitmapFactory.decodeFile(File("/data/local/tmp/nomad-test/$name").path)
        val recognizer = MenuTextRecognizer()
        val result = recognizer.recognizeDetailed(src, lang)
        recognizer.close()

        // One box per character. A tall, narrow line is vertical writing: its
        // characters are evenly spread down its own box.
        val chars = mutableListOf<OcrWord>()
        result.lines.forEach { line ->
            val tall = line.box.height() > line.box.width() * 1.6f
            if (tall) {
                val text = line.text.replace(" ", "")
                val step = line.box.height().toFloat() / max(1, text.length)
                text.forEachIndexed { i, c ->
                    val top = line.box.top + (i * step).toInt()
                    val bottom = line.box.top + ((i + 1) * step).toInt()
                    chars += OcrWord(c.toString(), android.graphics.Rect(line.box.left, top, line.box.right, bottom))
                }
            } else {
                line.words.forEach { chars += it }
            }
        }
        val heights = chars.map { it.box.height() }.sorted()
        val median = if (heights.isEmpty()) 1 else heights[heights.size / 2]
        val tolerance = (median * 0.7f).coerceAtLeast(1f)

        val rows = mutableListOf<MutableList<OcrWord>>()
        val centers = mutableListOf<Float>()
        chars.sortedBy { it.box.centerY() }.forEach { c ->
            val index = rows.indices.minByOrNull { abs(centers[it] - c.box.centerY()) }
            val near = index != null && abs(centers[index]!! - c.box.centerY()) <= tolerance
            if (near) {
                rows[index!!] += c
                centers[index] = rows[index].sumOf { it.box.centerY() } / rows[index].size.toFloat()
            } else {
                rows += mutableListOf(c)
                centers += c.box.centerY().toFloat()
            }
        }

        val report = StringBuilder()
        report.appendLine("source ${src.width}x${src.height} lines=${result.lines.size} chars=${chars.size} median=$median")
        rows.sortedBy { it.minOf { c -> c.box.centerY() } }.forEach { row ->
            val sorted = row.sortedBy { it.box.left }
            // Word runs: characters closer than a wide gap belong together.
            val gapLimit = (median * 1.1f)
            val words = mutableListOf<MutableList<OcrWord>>()
            sorted.forEach { c ->
                val last = words.lastOrNull()?.lastOrNull()
                if (last != null && c.box.left - last.box.right <= gapLimit) words.last() += c
                else words += mutableListOf(c)
            }
            val text = words.joinToString(" ") { w ->
                val left = w.minOf { it.box.left }
                val right = w.maxOf { it.box.right }
                val top = w.minOf { it.box.top }
                val bottom = w.maxOf { it.box.bottom }
                "[$left,$top,$right,$bottom]${w.joinToString("") { it.text }}"
            }
            report.appendLine(text)
        }
        val out = File(context.getExternalFilesDir(null), "ocr").apply { mkdirs() }
        File(out, "rows-${name.substringBeforeLast('.')}.txt").writeText(report.toString())
    }
}
