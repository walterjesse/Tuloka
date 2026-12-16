package app.tuloka.domain.repository

/** Publishes the shared Loka's roles and folder rules to the chat, and pulls other devices'. */
interface LokaStateSync {

    /** Applies a newer remote document locally, or publishes local changes that are newer. */
    suspend fun sync(chatId: Long)

    /** Records a local change and publishes the whole ACL; failures stay local for the next sync. */
    suspend fun changed(chatId: Long)
}
