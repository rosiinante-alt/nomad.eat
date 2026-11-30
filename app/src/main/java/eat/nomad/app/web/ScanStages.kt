package eat.nomad.app.web

/**
 * The three things a scan does, in the order it does them.
 *
 * The names are the page's: the scan screen shows them, and the phone reports
 * them as it goes so the screen can say what it is actually waiting for.
 */
enum class ScanStage(val wire: String) {
    Reading("reading"),
    Translating("translating"),
    Arranging("arranging"),
}

/**
 * Reports a scan's progress to the page, once per stage and only forwards.
 *
 * A scan can revisit a step (a cloud attempt that falls back to the phone
 * decodes twice), but the screen must never walk backwards — "Reading menu…"
 * after "Arranging courses…" reads as a restart. Reporting is best-effort: a
 * page that has gone away must not fail the scan.
 */
class ScanStages(private val emit: (String) -> Unit) {

    private var furthest = -1

    fun report(stage: ScanStage) {
        if (stage.ordinal <= furthest) return
        furthest = stage.ordinal
        runCatching { emit(stage.wire) }
    }
}
