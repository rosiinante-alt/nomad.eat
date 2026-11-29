package eat.nomad.app.ai

import kotlinx.serialization.Serializable

/**
 * A rectangle in the pixels of the photo.
 *
 * The offline decoder reasons about boxes only — which word sits over which
 * price — so the geometry is plain data, free of Android types. That keeps the
 * decoder runnable on a plain JVM, where a captured page can be replayed as
 * often as needed while the layout rules are being tuned.
 */
@Serializable
data class Box(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    fun width(): Int = right - left
    fun height(): Int = bottom - top
    fun centerX(): Int = (left + right) / 2
    fun centerY(): Int = (top + bottom) / 2
}

/** One recognized word and where it sits on the photo. */
@Serializable
data class PageWord(val text: String, val box: Box)

/** One recognized line: the words printed on it. */
@Serializable
data class PageLine(
    val text: String,
    val box: Box,
    val words: List<PageWord> = emptyList(),
)

/**
 * A whole page of OCR: the words a menu is made of, and where they are.
 *
 * This is the only thing the offline decoder sees. It is captured from the
 * camera in the app and replayed in the decoder's tests.
 */
@Serializable
data class MenuPage(val lines: List<PageLine>) {
    /** Everything the recognizer read, line by line. */
    val text: String get() = lines.joinToString("\n") { it.text }

    /** The height of the printed page: the bottom of the lowest line. */
    val height: Int get() = lines.maxOfOrNull { it.box.bottom } ?: 0
}
