package eat.nomad.app.ai

/**
 * Turns raw SDK failures into something a traveller can act on.
 *
 * The offline path (deterministic order templates, on-device Nano) keeps
 * working, so every message says what still works.
 */
object AiErrors {

    fun friendly(error: Throwable?): String {
        val raw = error?.message.orEmpty()
        val lower = raw.lowercase()

        return when {
            lower.contains("app check") || lower.contains("appcheck") ->
                "Cloud AI is blocked by App Check. Register the debug token " +
                    "(docs/FIREBASE_SETUP.md) — the offline path still works."

            lower.contains("app attestation") ->
                "Cloud AI is blocked by App Check. Register the debug token " +
                    "(docs/FIREBASE_SETUP.md) — the offline path still works."

            lower.contains("quota") || lower.contains("429") ->
                "The cloud AI quota is used up right now. The offline path still works."

            lower.contains("401") || lower.contains("403") ->
                "The cloud AI call was rejected (check the API key and App Check). " +
                    "The offline path still works."

            lower.contains("timeout") || lower.contains("timed out") ->
                "The AI took too long to answer. Try again — the offline path still works."

            lower.contains("no network") || lower.contains("network") ->
                "No connection, and this device has no on-device model yet. " +
                    "Try the sample menu, or connect once to download the offline model."

            lower.contains("on-device") || lower.contains("ondevice") ->
                "No on-device model on this phone yet. Download it once, " +
                    "then nomad.eat works with no connection at all."

            raw.isBlank() -> "Something went wrong. Try again."
            else -> raw
        }
    }
}
