package app.tuloka.desktop.transfer

import app.tuloka.core.transfer.DamagedUploadNotifier
import app.tuloka.core.transfer.DamagedUploads

class DesktopDamagedUploadNotifier(
    private val damagedUploads: DamagedUploads
) : DamagedUploadNotifier {

    override fun report(fileName: String) = damagedUploads.add(fileName)
}
