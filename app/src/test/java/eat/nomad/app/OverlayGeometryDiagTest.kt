package eat.nomad.app

import eat.nomad.app.ai.Box
import eat.nomad.app.ai.LocalMenuDecoder
import eat.nomad.app.ai.MenuPage
import eat.nomad.app.ai.PageLine
import eat.nomad.app.ai.PageWord
import eat.nomad.app.translate.PhraseTranslator
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Test
import java.io.File

/**
 * Temporary diagnostic: replicate MenuAnchorer.matchWords (android.graphics.Rect
 * is stubbed on the host JVM) and print the overlay pills the web view would draw
 * for a captured scan.
 */
class OverlayGeometryDiagTest {

    private fun normalize(s: String) = s.replace(Regex("[\\s\\p{Punct}]"), "").lowercase()

    private data class R(val l: Int, val t: Int, val r: Int, val b: Int) {
        val w get() = r - l
        val h get() = b - t
    }

    /** Same loop as MenuAnchorer.matchWords, over the fixture's own boxes. */
    private fun matchWords(localName: String, lines: List<PageLine>): R? {
        val target = normalize(localName)
        if (target.isEmpty()) return null
        var best: List<PageWord> = emptyList()
        var bestScore = 0f
        for (line in lines) {
            val words = line.words.filter { normalize(it.text).isNotEmpty() }.sortedBy { it.box.left }
            for (start in words.indices) {
                var joined = ""
                for (end in start until minOf(words.size, start + 10)) {
                    joined += normalize(words[end].text)
                    if (target.contains(joined) && joined.length >= 3) {
                        val score = joined.length.toFloat() / target.length
                        if (score > bestScore) {
                            bestScore = score
                            best = words.subList(start, end + 1)
                        }
                    }
                    if (!target.contains(joined) && !joined.contains(target)) break
                }
            }
        }
        if (best.isEmpty()) return null
        return R(best.minOf { it.box.left }, best.minOf { it.box.top }, best.maxOf { it.box.right }, best.maxOf { it.box.bottom })
    }

    private fun matchLine(localName: String, lines: List<PageLine>): R? {
        val needle = normalize(localName)
        val exact = lines.indices.filter { normalize(lines[it].text).contains(needle) }
        if (exact.isNotEmpty()) {
            val i = exact.minBy { lines[it].text.length }
            return lines[i].box.let { R(it.left, it.top, it.right, it.bottom) }
        }
        return null
    }

    @Test
    fun printsOverlayGeometry() {
        val page = Json { ignoreUnknownKeys = true }
            .decodeFromString(MenuPage.serializer(), File("src/test/resources/s24-chinese.json").readText())
        val kept = page.lines.filter { l ->
            val lw = (l.box.right - l.box.left).coerceAtLeast(1)
            val lh = (l.box.bottom - l.box.top).coerceAtLeast(1)
            lh <= lw * 3
        }
        val result = runBlocking { LocalMenuDecoder(PhraseTranslator()).apply { loggingEnabled = false }.decode(page) }
        val w = page.lines.maxOf { it.box.right }
        val h = page.lines.maxOf { it.box.bottom }

        println("PAGE ${w}x$h dishes=${result.menu.dishes.size}")
        result.menu.dishes.forEachIndexed { i, dish ->
            val used = matchWords(dish.localName, kept) ?: matchLine(dish.localName, kept)
            val english = dish.englishName
            if (used == null) {
                println("%2d MISSING %-22s -> %s".format(i, dish.localName, english))
                return@forEachIndexed
            }
            val pw = used.w / w.toFloat() * 100
            val ph = used.h / h.toFloat() * 100
            val pillW = minOf(64f, maxOf(14f, pw))
            val lines = if (english.length > 20 && used.w.toFloat() / used.h < 5.5f) 2 else 1
            val perLine = Math.ceil(english.length.toDouble() / lines).toInt()
            val rawFs = maxOf(w * 0.025f, minOf(used.h.toFloat() / lines * 0.9f, used.w.toFloat() / (perLine * 0.52f)))
            val fsPct = maxOf(2.2f, rawFs / w * 100)
            val charsPerLine = maxOf(1, ((pillW - fsPct * 0.5f) / (fsPct * 0.52f)).toInt())
            val renderedLines = Math.ceil(english.length.toDouble() / charsPerLine).toInt()
            val renderedH = renderedLines * fsPct * 1.05f
            println(
                "%2d %-20s -> %-34s box=%4.1f%%x%4.1f%% pillW=%4.1f%% fs=%4.1fcqw fit=%dch/line need=%d lines h=%4.1f%% %s"
                    .format(i, dish.localName, english, pw, ph, pillW, fsPct, charsPerLine, renderedLines, renderedH,
                        if (renderedLines > 4 || renderedH > 12f) "CLIPPED" else ""),
            )
        }
    }
}
