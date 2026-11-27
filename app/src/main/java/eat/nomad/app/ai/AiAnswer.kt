package eat.nomad.app.ai

/** Result returned by an inference pipeline, including where it ran. */
data class AiAnswer<T>(
    val value: T,
    val source: AiSource,
)

enum class AiSource {
    ON_DEVICE,
    IN_CLOUD,
}
