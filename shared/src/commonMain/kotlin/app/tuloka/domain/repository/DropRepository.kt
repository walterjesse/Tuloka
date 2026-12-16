package app.tuloka.domain.repository

import app.tuloka.core.common.AppResult
import app.tuloka.domain.model.DriveFile
import app.tuloka.domain.model.DriveFolder
import kotlinx.coroutines.flow.Flow

/** What happened to a batch of files handed to the Drop. */
data class DropSendReport(val added: Int, val copied: Int, val failed: Int) {

    val total: Int get() = added + copied

    val isFailure: Boolean get() = total == 0 && failed > 0
}

data class DropDownloadReport(val queued: Int, val waitingForWifi: Boolean) {

    companion object {
        val NONE = DropDownloadReport(0, false)
    }
}

/**
 * A shared folder inside the active Loka that carries hand-picked files between the phones and
 * computers signed in to the same account. Every device sees the same folder after sync, so the
 * Drop needs no server, pairing code or local network.
 */
interface DropRepository {

    fun observeFolder(): Flow<DriveFolder?>

    /** Files another device added that have no local copy yet, newest first. */
    fun observeArrivals(): Flow<List<DriveFile>>

    suspend fun folderId(): String?

    suspend fun send(references: List<String>): DropSendReport

    /** Copies already-indexed files into the Drop, server side when they are backed up. */
    suspend fun addExisting(fileIds: List<String>): AppResult<Int>

    /** Writes [text] as a small note file in the Drop, so links and codes move between devices too. */
    suspend fun sendText(text: String, title: String? = null): AppResult<String>

    suspend fun downloadArrivals(): DropDownloadReport

    /** Used by background watchers; respects the user's auto-download and Wi-Fi settings. */
    suspend fun autoDownloadArrivals(): DropDownloadReport

    suspend fun markArrivalsSeen()

    companion object {
        /** Fixed so every signed-in device creates and finds the same folder. */
        const val FOLDER_NAME = "Tuloka Drop"
    }
}
