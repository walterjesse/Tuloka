package app.tuloka.desktop.transfer

import app.tuloka.core.transfer.TransferErrorMessages
import app.tuloka.presentation.common.Formatters
import app.tuloka.desktop.resources.Res
import app.tuloka.desktop.resources.transfer_error_cache_full
import app.tuloka.desktop.resources.transfer_error_decryption_failed
import app.tuloka.desktop.resources.transfer_error_destination_full
import app.tuloka.desktop.resources.transfer_error_download_ended
import app.tuloka.desktop.resources.transfer_error_download_stalled
import app.tuloka.desktop.resources.transfer_error_downloaded_missing
import app.tuloka.desktop.resources.transfer_error_file_record_missing
import app.tuloka.desktop.resources.transfer_error_key_missing
import app.tuloka.desktop.resources.transfer_error_local_file_gone
import app.tuloka.desktop.resources.transfer_error_no_file_reference
import app.tuloka.desktop.resources.transfer_error_no_local_copy
import app.tuloka.desktop.resources.transfer_error_no_remote_copy
import app.tuloka.desktop.resources.transfer_error_permission_denied
import app.tuloka.desktop.resources.transfer_error_rate_limited
import app.tuloka.desktop.resources.transfer_error_rate_limited_for
import app.tuloka.desktop.resources.transfer_error_save_failed
import app.tuloka.desktop.resources.transfer_error_unexpected
import app.tuloka.desktop.resources.transfer_error_upload_damaged
import app.tuloka.desktop.resources.transfer_error_upload_ended
import app.tuloka.desktop.resources.transfer_error_upload_stalled
import app.tuloka.desktop.resources.transfer_error_verify_failed
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

class DesktopTransferErrorMessages : TransferErrorMessages {

    override val keyMissing by resource(Res.string.transfer_error_key_missing)

    override val noFileReference by resource(Res.string.transfer_error_no_file_reference)

    override val fileRecordMissing by resource(Res.string.transfer_error_file_record_missing)

    override val noLocalCopy by resource(Res.string.transfer_error_no_local_copy)

    override val localFileGone by resource(Res.string.transfer_error_local_file_gone)

    override val uploadEnded by resource(Res.string.transfer_error_upload_ended)

    override val uploadStalled by resource(Res.string.transfer_error_upload_stalled)

    override val uploadDamaged by resource(Res.string.transfer_error_upload_damaged)

    override val downloadEnded by resource(Res.string.transfer_error_download_ended)

    override val downloadStalled by resource(Res.string.transfer_error_download_stalled)

    override val downloadedMissing by resource(Res.string.transfer_error_downloaded_missing)

    override val noRemoteCopy by resource(Res.string.transfer_error_no_remote_copy)

    override val decryptionFailed by resource(Res.string.transfer_error_decryption_failed)

    override val saveFailed by resource(Res.string.transfer_error_save_failed)

    override val verifyFailed by resource(Res.string.transfer_error_verify_failed)

    override val unexpected by resource(Res.string.transfer_error_unexpected)

    override val permissionDenied by resource(Res.string.transfer_error_permission_denied)

    override val rateLimited by resource(Res.string.transfer_error_rate_limited)

    override fun rateLimitedFor(seconds: Int): String = runBlocking {
        getString(Res.string.transfer_error_rate_limited_for, seconds.toString())
    }

    override fun destinationFull(neededBytes: Long): String = runBlocking {
        getString(Res.string.transfer_error_destination_full, Formatters.bytes(neededBytes))
    }

    override fun cacheFull(neededBytes: Long): String = runBlocking {
        getString(Res.string.transfer_error_cache_full, Formatters.bytes(neededBytes))
    }

    private fun resource(resource: StringResource) = lazy {
        runBlocking { getString(resource) }
    }
}
