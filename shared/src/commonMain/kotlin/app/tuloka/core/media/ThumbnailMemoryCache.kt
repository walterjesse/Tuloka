package app.tuloka.core.media

interface ThumbnailMemoryCache {

    fun remove(fileId: String)

    fun clear()
}
