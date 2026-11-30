package eat.nomad.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eat.nomad.app.ocr.MenuTextRecognizer
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.roundToInt

/**
 * Reads one pushed photo at several scales and prints what each read looks
 * like, to find the type size ML Kit needs on a dense menu.
 *
 *   adb push menu.png /data/local/tmp/nomad-test/
 *   adb shell am instrument -w -e menu menu.png -e class eat.nomad.app.OcrScaleProbeTest \
 *       eat.nomad.test/androidx.test.runner.AndroidJUnitRunner
 */
@RunWith(AndroidJUnit4::class)
class OcrScaleProbeTest {

    @Test
    fun readsAtSeveralScales() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val args = InstrumentationRegistry.getArguments()
        val name = args.getString("menu") ?: "hd-sichuan.png"
        val file = File("/data/local/tmp/nomad-test/$name")
        val src = BitmapFactory.decodeFile(file.path)
        val recognizer = MenuTextRecognizer()
        val report = StringBuilder()
        report.appendLine("source ${src.width}x${src.height}")
        val scales = (args.getString("scales") ?: "1,1.25,1.5").split(",").map { it.trim().toFloat() }
        for (scale in scales) {
            val bmp = Bitmap.createScaledBitmap(
                src,
                (src.width * scale).roundToInt(),
                (src.height * scale).roundToInt(),
                true,
            )
            val started = System.currentTimeMillis()
            val result = runCatching { recognizer.recognizeDetailed(bmp, "zh") }.getOrNull()
            report.appendLine(
                "scale=$scale ${bmp.width}x${bmp.height} " +
                    if (result == null) "FAILED" else
                        "lines=${result.lines.size} chars=${result.text.length} ms=${System.currentTimeMillis() - started}",
            )
            result?.let { r ->
                r.lines.forEach { line ->
                    report.appendLine(
                        "  ${line.text} [${line.box.left},${line.box.top},${line.box.right},${line.box.bottom}]",
                    )
                }
            }
            if (bmp != src) bmp.recycle()
        }
        recognizer.close()
        val out = File(context.getExternalFilesDir(null), "ocr").apply { mkdirs() }
        File(out, "scale-${name.substringBeforeLast('.')}.txt").writeText(report.toString())
    }
}
