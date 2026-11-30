package eat.nomad.app

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eat.nomad.app.ocr.MenuTextRecognizer
import eat.nomad.app.ocr.OcrWord
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs

/**
 * Rebuilds horizontal text rows out of character boxes. A dense menu is
 * sometimes read as vertical columns (a column of first characters becomes
 * one tall line); clustering the characters by their centre line puts the
 * rows back in reading order. This probe prints the rebuilt rows so a fix in
 * the pipeline can be judged without a full scan.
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

        val chars = mutableListOf<OcrWord>()
        result.lines.forEach { line ->
            if (line.words.size > 1) chars += line.words
            else line.words.forEach { w -> w.text.forEach { chars += OcrWord(it.toString(), w.box) } }
        }
        val heights = chars.map { it.box.height() }.sorted()
        val median = if (heights.isEmpty()) 1 else heights[heights.size / 2]
        val tolerance = (median * 0.55f).coerceAtLeast(1f)

        val rows = mutableListOf<MutableList<OcrWord>>()
        val centers = mutableListOf<Float>()
        chars.sortedBy { it.box.centerY() }.forEach { c ->
            val index = rows.indices.minByOrNull { abs(centers[it] - c.box.centerY()) }
            val near = index != null && abs(centers[index]!! - c.box.centerY()) <= tolerance
            if (near) rows[index!!] += c else {
                rows += mutableListOf(c)
                centers += c.box.centerY().toFloat()
            }
            if (near) {
                centers[index!!] = rows[index!!].sumOf { it.box.centerY() } / rows[index!!].size.toFloat()
            }
        }

        val report = StringBuilder()
        report.appendLine("source ${src.width}x${src.height} lines=${result.lines.size} chars=${chars.size} median=${median}")
        rows.sortedBy { it.minOf { c -> c.box.top } }.forEach { row ->
            val text = row.sortedBy { it.box.left }.joinToString("") { it.text }
            val left = row.minOf { it.box.left }
            val top = row.minOf { it.box.top }
            val right = row.maxOf { it.box.right }
            val bottom = row.maxOf { it.box.bottom }
            report.appendLine("$text [$left,$top,$right,$bottom]")
        }
        val out = File(context.getExternalFilesDir(null), "ocr").apply { mkdirs() }
        File(out, "rows-${name.substringBeforeLast('.')}.txt").writeText(report.toString())
    }
}
