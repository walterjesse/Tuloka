package app.tuloka.core.transfer

fun interface DamagedUploadNotifier {
    fun report(fileName: String)
}
