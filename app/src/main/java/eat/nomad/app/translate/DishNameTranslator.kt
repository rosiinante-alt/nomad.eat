package eat.nomad.app.translate

/**
 * Turns a printed Chinese dish name into the English a menu would print.
 *
 * Three steps, most certain first:
 *
 * 1. **The dish is known.** Its name matches [DishLexicon.dishes], exactly or
 *    within one camera misread (尧全鱼 for 烧全鱼, 干蝙牛肉丝 for 干煸牛肉丝),
 *    so its idiomatic English is used.
 * 2. **The name is a composition.** It is segmented into known words — a
 *    cooking method, a flavour, an ingredient — and the English is assembled
 *    in that order: 油炸花生米 is "Deep-fried peanuts", not "fried flowers".
 * 3. **Nothing is known.** The caller falls back to the phrase translator.
 *
 * The composer never guesses at an unknown name: if less than half of the
 * printed characters are words the vocabulary knows, it declines and the
 * machine translator gets its turn.
 */
object DishNameTranslator {

    /** The longest vocabulary word, in characters. */
    private const val MAX_TERM = 6

    /** Share of a name the vocabulary must know before composing it. */
    private const val MIN_COVERAGE = 0.5f

    /** Share that makes the whole printed name the dish, odd glyph and all. */
    private const val MIN_WHOLE_COVERAGE = 0.8f

    /** Share of a name a known dish must cover before it is that dish. */
    private const val MIN_DISH_COVERAGE = 0.6f

    /** The shortest stretch of a merged line that can stand as a dish. */
    private const val MIN_COMPOSED = 3

    /** Gaps a camera leaves between a dish and the cells beside it. */
    private val SEGMENT_GAP = Regex("[\\s\\u00B7\\u3001\\u3002\\uFF0C|/]+")

    /** Characters whose traditional form is printed on some menus. */
    private val VARIANTS = mapOf(
        '紅' to '红', '雞' to '鸡', '麵' to '面', '豬' to '猪', '蔥' to '葱',
        '鮮' to '鲜', '魚' to '鱼', '涼' to '凉', '廣' to '广', '條' to '条',
        '蘿' to '萝', '蔔' to '卜', '兒' to '儿', '燉' to '炖', '燒' to '烧',
        '醬' to '酱', '蝦' to '虾', '餅' to '饼', '餃' to '饺', '腸' to '肠',
        '滷' to '卤', '醃' to '腌', '燙' to '烫', '湯' to '汤', '飯' to '饭',
        '絲' to '丝', '塊' to '块', '盤' to '盘', '鍋' to '锅', '媽' to '妈',
        '內' to '内',
        '捲' to '卷', '餛' to '馄', '飩' to '饨', '饅' to '馒', '頭' to '头',
        '臘' to '腊', '鹽' to '盐', '燜' to '焖', '燴' to '烩', '燻' to '熏',
        '黃' to '黄', '撈' to '捞', '濾' to '滤', '鵝' to '鹅', '鴨' to '鸭',
        '貝' to '贝', '蜆' to '蚬', '蠣' to '蛎', '鱔' to '鳝', '鰻' to '鳗',
        '魷' to '鱿', '鮑' to '鲍', '蓋' to '盖', '澆' to '浇', '滷' to '卤',
        '臺' to '台', '檯' to '台', '髮' to '发', '鬆' to '松', '醜' to '丑',
    )

    /** Words as menus misprint or variantly spell them, and the word they are. */
    private val aliases = mapOf(
        "牛娃" to "牛蛙",
        "蕃茄" to "番茄",
        "豆鼓" to "豆豉",
        "蒜茸" to "蒜蓉",
        "生莱" to "生菜",
        "西紅" to "西红",
        "蕨跟粉" to "蕨根粉",
        // 肉 and 内 differ by one stroke and a camera reads 肉丝 as 内丝 on
        // half the menu; the same for the other cuts of pork.
        "内丝" to "肉丝",
        "内片" to "肉片",
        "内沫" to "肉沫",
        "内末" to "肉末",
        "内丁" to "肉丁",
        "内块" to "肉块",
        // 煸, 宫, 胗, 脊 and 麦 are routinely misread as their lookalikes.
        "干编" to "干煸",
        "干扁" to "干煸",
        "言保" to "宫保",
        "鸡診" to "鸡胗",
        "鸡珍" to "鸡胗",
        "里晉" to "里脊",
        "油表菜" to "油麦菜",
    )

    private val terms = DishLexicon.terms.associateBy { it.term }
    private val dishesByLength = DishLexicon.dishes
        .filter { it.first.length >= 3 }
        .groupBy { it.first.length }

    /**
     * The English name of [name], or null when the name is not food the
     * vocabulary can speak for.
     */
    fun translate(name: String, lang: String = "zh"): String? = when (lang) {
        "zh" -> translateChinese(name)
        "ja" -> JapaneseDishes.translate(name)
        else -> null
    }

    private fun translateChinese(name: String): String? {
        val han = keepHan(name)
        if (han.length < 2) return null
        knownDish(han)?.let { return it }
        return composeLine(name)
    }

    /**
     * The English of the dish printed on [line].
     *
     * A camera reads a menu in columns and often joins a dish to the cells
     * beside it: "糖拌西红柿 糖拌西红柿 红鱼块」" is one dish and two OCR
     * mistakes, and "天辣子鸡 未大盘鸡" is two dishes on one line. Each run of
     * hanzi between those gaps is a candidate dish; the most translated one
     * wins (a dish the vocabulary knows beats a merely composed one, and the
     * later candidate wins a tie, because the price follows the name).
     */
    private fun composeLine(line: String): String? {
        var bestScore = -1
        var best: String? = null
        val segments = line.split(SEGMENT_GAP).map { keepHan(it) }.filter { it.length >= 2 }
        for (han in segments) {
            val english = knownDish(han) ?: composePhrase(han) ?: continue
            // The longest segment is the dish; a tie goes to the later one,
            // because the price is printed after the name.
            val score = knownLetters(han)
            if (score >= bestScore) {
                bestScore = score
                best = english
            }
        }
        return best
    }

    /**
     * Is [name] worth asking the phrase model about?
     *
     * A Chinese dish name without a single word the vocabulary knows is
     * usually a heading or a line the camera mangled; the phrase model has
     * nothing to translate there and invents food instead. On a Japanese menu
     * every real name deserves the model, except the labels of an order form's
     * checkboxes ("あり/なし", "入り|抜き"), which are not dishes.
     */
    fun recognizes(name: String, lang: String = "zh"): Boolean = when (lang) {
        "zh" -> knownLetters(keepHan(name)) >= 1
        "ja" -> !JapaneseDishes.isFormOnly(name)
        else -> true
    }

    /** The idiomatic English of a dish this name is, or nearly is. */
    private fun knownDish(han: String): String? {
        DishLexicon.dishes.firstOrNull { it.first == han }?.let { return it.second }

        val maxLength = minOf(12, han.length)
        var best: Pair<Float, Int>? = null // coverage to score -> -distance
        var bestEnglish: String? = null
        for (length in maxLength downTo 3) {
            val candidates = dishesByLength[length] ?: continue
            for (start in 0..(han.length - length)) {
                val window = han.substring(start, start + length)
                for ((dish, english) in candidates) {
                    // A camera misread is repaired only on the name as printed.
                    // Inside a longer line the vocabulary takes only the dish
                    // exactly printed there — otherwise "豆角烧茄子" becomes
                    // "红烧茄子" because one character happens to be near.
                    val matches = if (han.length == length) nearMatch(window, dish) else window == dish
                    if (!matches) continue
                    val score = Pair(length.toFloat() / han.length, 0)
                    if (best == null || score.first > best!!.first) {
                        best = score
                        bestEnglish = english
                    }
                }
            }
        }
        val coverage = best?.first ?: return null
        return bestEnglish?.takeIf { coverage >= MIN_DISH_COVERAGE }
    }

    /**
     * Does the camera's [read] name [dish]?
     *
     * Chinese OCR errors are single-character substitutions — a wrong stroke,
     * a similar glyph — so one edit is allowed. On a three-character name the
     * substitution is only believed when it is the method character in front
     * of an ingredient the vocabulary knows (尧全鱼 for 烧全鱼): a character
     * the menu printed and the vocabulary knows (烤全鱼) is a different dish,
     * not a misread one, and "童子鸡" must not become "辣子鸡".
     */
    private fun nearMatch(read: String, dish: String): Boolean {
        if (read == dish) return true
        if (read.length != dish.length) return false
        if (read.length == 3) {
            return read.takeLast(2) == dish.takeLast(2) &&
                terms.containsKey(read.takeLast(2)) &&
                longestTermAt(read, 0) == null &&
                editDistance(read, dish, 2) == 1
        }
        val allowed = when {
            read.length >= 8 -> 2
            read.length >= 4 -> 1
            else -> 0
        }
        if (allowed == 0) return false
        val distance = editDistance(read, dish, allowed + 1)
        return distance <= allowed
    }

    /** Edit distance, giving up once it exceeds [cap]. */
    private fun editDistance(a: String, b: String, cap: Int): Int {
        if (a == b) return 0
        if (kotlin.math.abs(a.length - b.length) > cap) return cap + 1
        var previous = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in 1..a.length) {
            current[0] = i
            var rowMin = current[0]
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(
                    previous[j] + 1,
                    current[j - 1] + 1,
                    previous[j - 1] + cost,
                )
                rowMin = minOf(rowMin, current[j])
            }
            if (rowMin > cap) return cap + 1
            val swap = previous
            previous = current
            current = swap
        }
        return previous[b.length]
    }

    /** Assembles the English of a run of hanzi from the words it is built from. */
    private fun composePhrase(han: String): String? {
        // A dish printed with one glyph the camera misread is still the whole
        // dish: 豆豉鲮鱼油麦菜 with 鲮 read as 較 is "Black-bean leaf lettuce
        // with fish", not the "Leaf lettuce" of its last known word.
        composeExact(han, MIN_WHOLE_COVERAGE)?.let { return it }
        // The camera reads two menu columns as one line: "山烤全鱼" arrives
        // with a table of its neighbours' prices ("L魏獻辣職"). The dish is the
        // longest stretch of the line that is entirely made of known words,
        // so the words the camera invented are dropped instead of joining
        // the dish as sides.
        val longest = longestComposable(han)
        if (longest != null) return longest
        // Nothing is fully known: a name printed with one odd character may
        // still be worth composing when most of it is words the vocabulary
        // knows ("肉闷豆角" with 闷 for 焖).
        return composeExact(han)
    }

    /** The longest window of [han] built only from vocabulary words. */
    private fun longestComposable(han: String): String? {
        val max = minOf(12, han.length)
        for (length in max downTo MIN_COMPOSED) {
            for (start in 0..(han.length - length)) {
                val window = han.substring(start, start + length)
                if (knownLetters(window) != length) continue
                composeExact(window)?.let { return it }
            }
        }
        return null
    }

    /** The number of characters of [text] taken by vocabulary words. */
    private fun knownLetters(text: String): Int {
        var known = 0
        var index = 0
        while (index < text.length) {
            val term = longestTermAt(text, index) ?: run {
                index++
                continue
            }
            known += term.term.length
            index += term.term.length
        }
        return known
    }

    /** The English of a name, assembled word by word, or null when it has no head. */
    private fun composeExact(han: String, minCoverage: Float = MIN_COVERAGE): String? {
        val styles = mutableListOf<String>()
        val content = mutableListOf<DishLexicon.Term>()
        var lastContentStart = -1
        var known = 0
        var index = 0
        while (index < han.length) {
            val term = longestTermAt(han, index)
            if (term == null) {
                index++
                continue
            }
            known += term.term.length
            when (term.role) {
                // A word that ends the dish: "Sichuan" before the dish.
                DishLexicon.Role.STYLE, DishLexicon.Role.REGION -> styles += term.english
                else -> {
                    content += term
                    lastContentStart = index
                }
            }
            index += term.term.length
        }
        if (known.toFloat() / han.length < minCoverage) return null
        val head = content.removeLastOrNull() ?: return null
        if (head.role == DishLexicon.Role.CONDIMENT) return null
        // A dish name ends with its ingredient. Characters the camera did not
        // read before the ingredient are the cooking method ("脂牛娃" is a
        // braised bullfrog), and the ingredient still names the dish. Characters
        // it did not read after the ingredient are the rest of a word it never
        // finished: "尖椒豆" is 尖椒豆角, not "Green chili", and printing that
        // in the English column is a confident wrong answer.
        val headEnd = lastContentStart + head.term.length
        if (known < han.length && content.isEmpty() && styles.isEmpty() && headEnd < han.length) {
            return null
        }

        // The same ingredient printed twice ("肉焖豆角 肉焖豆角"), or the one
        // that is already the head of the dish, is not a second side.
        val sides = content.map { it.english }.distinct().filter { it != head.english }
        // "红烧" ("red-braised") already says "braised": keep the specific
        // word, not both.
        val modifiers = styles.distinct().filterNot { style ->
            styles.any { other -> other != style && other.endsWith(style) }
        }
        val phrases = modifiers + listOf(head.english)
        var english = phrases.joinToString(" ")
        if (sides.isNotEmpty()) {
            english += " with " + sides.joinToString(" and ")
        }
        return english.replaceFirstChar { it.uppercase() }
    }

    /** The longest vocabulary word that starts at [index], if any. */
    private fun longestTermAt(text: String, index: Int): DishLexicon.Term? {
        val max = minOf(MAX_TERM, text.length - index)
        for (length in max downTo 1) {
            val candidate = text.substring(index, index + length)
            terms[candidate]?.let { return it }
            aliases[candidate]?.let { canonical -> terms[canonical]?.let { return it } }
        }
        return null
    }

    /** The name with its traditional characters removed and only the hanzi kept. */
    private fun keepHan(text: String): String = buildString {
        for (c in text) {
            val h = VARIANTS[c] ?: c
            val code = h.code
            if (code in 0x4E00..0x9FFF || code in 0x3400..0x4DBF) append(h)
        }
    }
}
