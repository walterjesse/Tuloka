package app.tuloka.presentation.platform

import app.tuloka.core.lan.LanSourceFile
import java.io.File

/** Who this device is on the local network. */
data class LanIdentity(val deviceId: String, val deviceName: String)

/**
 * Turns picked file references into sendable LAN files. Desktop receives absolute paths; Android
 * receives either absolute paths or content URIs.
 */
fun interface LanSourceResolver {
    suspend fun resolve(references: List<String>): List<LanSourceFile>
}

/** A [LanSourceFile] backed by an ordinary file on disk. */
class FileLanSourceFile(private val file: File) : LanSourceFile {
    override val name: String = file.name
    override val sizeBytes: Long = file.length()
    override fun openStream() = file.inputStream()
}