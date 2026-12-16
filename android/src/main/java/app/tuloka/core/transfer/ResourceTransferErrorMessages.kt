package app.tuloka.core.transfer

import android.content.Context
import android.text.format.Formatter
import app.tuloka.R

class ResourceTransferErrorMessages(
    private val context: Context
) : TransferErrorMessages {

    override val keyMissing: String
        get() = context.getString(R.string.transfer_error_key_missing)

    override val noFileReference: String
        get() = context.getString(R.string.transfer_error_no_file_reference)

    override val fileRecordMissing: String
        get() = context.getString(R.string.transfer_error_file_record_missing)

    override val noLocalCopy: String
        get() = context.getString(R.string.transfer_error_no_local_copy)

    override val localFileGone: String
        get() = context.getString(R.string.transfer_error_local_file_gone)

    override val uploadEnded: String
        get() = context.getString(R.string.transfer_error_upload_ended)

    override val uploadStalled: String
        get() = context.getString(R.string.transfer_error_upload_stalled)

    override val uploadDamaged: String
        get() = context.getString(R.string.transfer_error_upload_damaged)

    override val downloadEnded: String
        get() = context.getString(R.string.transfer_error_download_ended)

    override val downloadStalled: String
        get() = context.getString(R.string.transfer_error_download_stalled)

    override val downloadedMissing: String
        get() = context.getString(R.string.transfer_error_downloaded_missing)

    override val noRemoteCopy: String
        get() = context.getString(R.string.transfer_error_no_remote_copy)

    override val decryptionFailed: String
        get() = context.getString(R.string.transfer_error_decryption_failed)

    override val saveFailed: String
        get() = context.getString(R.string.transfer_error_save_failed)

    override val verifyFailed: String
        get() = context.getString(R.string.transfer_error_verify_failed)

    override val unexpected: String
        get() = context.getString(R.string.transfer_error_unexpected)

    override val permissionDenied: String
        get() = context.getString(R.string.transfer_error_permission_denied)

    override val rateLimited: String
        get() = context.getString(R.string.transfer_error_rate_limited)

    override fun rateLimitedFor(seconds: Int): String =
        context.getString(R.string.transfer_error_rate_limited_for, seconds.toString())

    override fun destinationFull(neededBytes: Long): String = context.getString(
        R.string.transfer_error_destination_full,
        Formatter.formatFileSize(context, neededBytes)
    )

    override fun cacheFull(neededBytes: Long): String = context.getString(
        R.string.transfer_error_cache_full,
        Formatter.formatFileSize(context, neededBytes)
    )
}
