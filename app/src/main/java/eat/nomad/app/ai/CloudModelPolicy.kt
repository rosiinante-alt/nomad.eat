package eat.nomad.app.ai

/**
 * How the cloud leg behaves when the cloud says no.
 *
 * The catalogue of models moves: a name that answered yesterday can be gone
 * today, and a retired model answers with an error instead of a menu. So the
 * names are kept in a list and the next one is tried when — and only when —
 * the failure is about the model itself.
 *
 * Every other failure (no connection, refused, out of quota, a window that
 * is too small) is the same for every model, and the caller has to hear about
 * it instead of waiting through the whole list.
 */
object CloudModelPolicy {

    /** The name that answers today. */
    const val CURRENT = "gemini-3.8-flash"

    /**
     * The cloud models, in the order they are tried.
     *
     * The first is the model of the moment; the others are the names that
     * answer when the first is gone. `gemini-flash-latest` follows the
     * catalogue, `gemini-2.5-flash` is the long-lived one.
     */
    val NAMES: List<String> = listOf(CURRENT, "gemini-flash-latest", "gemini-2.5-flash")

    /**
     * Is this failure about the model itself?
     *
     * Then another name is worth trying: the menu is not lost to a change of
     * the catalogue.
     */
    fun isModelGone(message: String?): Boolean {
        val raw = (message ?: "").lowercase()
        return listOf(
            "no longer available",
            "is not found",
            "not found",
            "not supported",
            "invalid model",
            "unknown model",
        ).any { raw.contains(it) }
    }

    /**
     * Did the model run out of room?
     *
     * The answer was longer than the window it was given, so the window is
     * the thing to change: the same question with more room answers.
     */
    fun ranOutOfRoom(message: String?): Boolean {
        val raw = (message ?: "").lowercase()
        return raw.contains("max_tokens") || raw.contains("max tokens")
    }

    /** A temporary service-capacity error may succeed on another cloud model. */
    fun isCapacityFailure(message: String?): Boolean {
        val raw = (message ?: "").lowercase()
        return listOf("high demand", "overloaded", "resource_exhausted", "503").any(raw::contains)
    }
}
