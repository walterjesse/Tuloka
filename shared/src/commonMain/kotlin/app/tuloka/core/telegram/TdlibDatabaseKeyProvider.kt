package app.tuloka.core.telegram

interface TdlibDatabaseKeyProvider {
    fun databaseKey(): ByteArray
}
