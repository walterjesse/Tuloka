package app.tuloka.core.media

data class MediaInfo(
    val width: Int?,
    val height: Int?,
    val durationMs: Long?,
    val capturedAt: Long? = null
)
