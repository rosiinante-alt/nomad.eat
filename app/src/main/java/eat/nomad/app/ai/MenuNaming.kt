package eat.nomad.app.ai

/**
 * What the journal calls a scanned menu.
 *
 * A menu names the place at the top, in the biggest type it has. The cloud
 * reads that name — and can repair the noise the camera put into it — so it
 * comes first. The printed line itself is the fallback, and the cloud's
 * description of the place is the last resort: a description is not a name.
 */
object MenuNaming {

    /** The longest a name may be before it is cut. */
    private const val MAX_LENGTH = 48

    fun choose(cloudName: String?, printedTitle: String?, cloudContext: String?): String {
        cloudName?.trim()?.takeIf { it.isNotEmpty() }?.let { return it.take(MAX_LENGTH) }
        printedTitle?.trim()?.takeIf { it.isNotEmpty() }?.let { return it.take(MAX_LENGTH) }
        return cloudContext?.trim()?.take(MAX_LENGTH)?.takeIf { it.isNotEmpty() } ?: "Scanned menu"
    }
}
