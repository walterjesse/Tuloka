package app.tuloka.core.lan

import app.tuloka.core.lan.LanProtocol.KIND_CONTROL
import app.tuloka.core.lan.LanProtocol.KIND_FILE_CHUNK
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** Where a receiver has decided to put an accepted transfer. */
data class LanReceiveTarget(val directory: File)

sealed interface LanSendResult {
    data class Sent(val files: Int, val bytes: Long) : LanSendResult
    data class Rejected(val reason: String) : LanSendResult
    data class Failed(val message: String) : LanSendResult
}

sealed interface LanReceiveResult {
    data class Received(val files: Int, val bytes: Long, val directory: File) : LanReceiveResult
    /** The person on the receiving device declined. */
    data object Declined : LanReceiveResult
    /** The PIN the sender typed does not match the one being shown. */
    data object WrongPin : LanReceiveResult
    data class Failed(val message: String) : LanReceiveResult
}

/**
 * Moves files between two Tuloka devices over a connected pair of streams.
 *
 * The receiver shows a PIN and publishes a salt; the sender types the PIN. Both derive the same
 * AES key, and everything after the handshake is sealed. The receiver verifies each file's
 * SHA-256 before keeping it and refuses any name that tries to leave the target folder.
 */
class LanTransferEngine(private val crypto: LanCrypto = LanCrypto()) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /**
     * Receiver half. Sends [LanHello], reads the sealed manifest, asks [resolveTarget] where the
     * files should land, then writes the chunks it is sent.
     */
    suspend fun receive(
        input: InputStream,
        output: OutputStream,
        pin: String,
        deviceId: String,
        deviceName: String,
        resolveTarget: suspend (List<LanFileEntry>) -> LanReceiveTarget?,
        onProgress: (fileIndex: Int, bytesWritten: Long, totalBytes: Long) -> Unit = { _, _, _ -> }
    ): LanReceiveResult = withContext(Dispatchers.IO) {
        try {
            val salt = crypto.newSalt()
            val key = crypto.deriveKey(pin, salt)
            val hello = LanHello(LanProtocol.VERSION, LanCrypto.encodeSalt(salt), deviceId, deviceName)
            LanIo.writeFrame(output, json.encodeToString(LanHello.serializer(), hello).encodeToByteArray())

            val manifestBlob = LanIo.readFrame(input)
                ?: return@withContext LanReceiveResult.Failed("sender closed before sending files")
            val manifestPlain = try {
                crypto.open(key, manifestBlob)
            } catch (e: Exception) {
                return@withContext LanReceiveResult.WrongPin
            }
            if (manifestPlain.isEmpty() || manifestPlain[0] != KIND_CONTROL) {
                return@withContext LanReceiveResult.Failed("unexpected first message")
            }
            val manifest = runCatching {
                json.decodeFromString(
                    LanControl.serializer(),
                    String(manifestPlain.copyOfRange(1, manifestPlain.size))
                )
            }.getOrNull() as? LanControl.Manifest
                ?: return@withContext LanReceiveResult.Failed("expected a file manifest")

            val target = resolveTarget(manifest.files)
            if (target == null) {
                LanIo.writeFrame(output, sealControl(key, LanControl.Accept(false, "declined")))
                return@withContext LanReceiveResult.Declined
            }
            LanIo.writeFrame(output, sealControl(key, LanControl.Accept(true)))

            val directory = target.directory
            directory.mkdirs()
            val totalBytes = manifest.files.sumOf { it.sizeBytes }
            var writtenBytes = 0L
            var fileIndex = -1
            var digest: MessageDigest? = null
            var outFile: File? = null
            var out: OutputStream? = null

            while (true) {
                val blob = LanIo.readFrame(input) ?: break
                val plaintext = crypto.open(key, blob)
                if (plaintext.isEmpty()) continue
                when (plaintext[0]) {
                    KIND_FILE_CHUNK -> {
                        val index = ByteBuffer.wrap(plaintext, 1, 4).int
                        val body = plaintext.copyOfRange(5, plaintext.size)
                        if (index != fileIndex) {
                            out?.close()
                            fileIndex = index
                            digest = MessageDigest.getInstance("SHA-256")
                            outFile = uniqueFile(directory, manifest.files.getOrNull(index)?.name ?: "file-$index")
                            out = outFile.outputStream()
                        }
                        digest!!.update(body)
                        out!!.write(body)
                        writtenBytes += body.size
                        onProgress(index, writtenBytes, totalBytes)
                    }

                    KIND_CONTROL -> {
                        val control = runCatching {
                            json.decodeFromString(
                                LanControl.serializer(),
                                String(plaintext.copyOfRange(1, plaintext.size))
                            )
                        }.getOrNull()
                        when (control) {
                            is LanControl.FileDone -> {
                                out?.close()
                                out = null
                                val actual = if (fileIndex == control.fileIndex && digest != null) {
                                    digest.digest().toHex()
                                } else {
                                    // No chunks arrived for this file, so it is empty.
                                    outFile = uniqueFile(
                                        directory,
                                        manifest.files.getOrNull(control.fileIndex)?.name
                                            ?: "file-${control.fileIndex}"
                                    )
                                    outFile.outputStream().use { }
                                    MessageDigest.getInstance("SHA-256").digest().toHex()
                                }
                                if (control.sha256 != actual) {
                                    outFile?.delete()
                                    return@withContext LanReceiveResult.Failed("file checksum mismatch")
                                }
                            }

                            LanControl.TransferDone -> {
                                out?.close()
                                return@withContext LanReceiveResult.Received(
                                    manifest.files.size,
                                    writtenBytes,
                                    directory
                                )
                            }

                            LanControl.Cancel -> return@withContext LanReceiveResult.Declined
                            is LanControl.Failure -> return@withContext LanReceiveResult.Failed(control.message)
                            else -> Unit
                        }
                    }
                }
            }
            out?.close()
            LanReceiveResult.Failed("transfer ended early")
        } catch (e: Exception) {
            LanReceiveResult.Failed(e.message ?: e::class.simpleName ?: "receive failed")
        }
    }

    /**
     * Sender half. Reads the receiver's [LanHello], seals the manifest, waits for acceptance, then
     * streams every file in chunks.
     */
    suspend fun send(
        input: InputStream,
        output: OutputStream,
        pin: String,
        sources: List<LanSourceFile>,
        onProgress: (fileIndex: Int, bytesSent: Long, totalBytes: Long) -> Unit = { _, _, _ -> }
    ): LanSendResult = withContext(Dispatchers.IO) {
        try {
            val helloBlob = LanIo.readFrame(input)
                ?: return@withContext LanSendResult.Failed("receiver did not answer")
            val hello = json.decodeFromString(LanHello.serializer(), String(helloBlob))
            if (hello.version != LanProtocol.VERSION) {
                return@withContext LanSendResult.Failed("incompatible protocol version ${hello.version}")
            }
            val key = crypto.deriveKey(pin, LanCrypto.decodeSalt(hello.salt))

            val manifest = LanControl.Manifest(sources.map { LanFileEntry(it.name, it.sizeBytes) })
            LanIo.writeFrame(output, sealControl(key, manifest))

            val acceptBlob = LanIo.readFrame(input)
                ?: return@withContext LanSendResult.Failed("receiver closed the connection")
            val accept = openControl(key, acceptBlob) as? LanControl.Accept
                ?: return@withContext LanSendResult.Failed("receiver did not accept (wrong PIN?)")
            if (!accept.accepted) return@withContext LanSendResult.Rejected(accept.reason)

            val totalBytes = sources.sumOf { it.sizeBytes }
            var sentBytes = 0L
            sources.forEachIndexed { index, source ->
                val digest = MessageDigest.getInstance("SHA-256")
                source.openStream().use { stream ->
                    val buffer = ByteArray(LanProtocol.CHUNK_SIZE)
                    while (true) {
                        val read = stream.read(buffer)
                        if (read == -1) break
                        if (read == 0) continue
                        digest.update(buffer, 0, read)
                        val chunk = ByteArray(5 + read)
                        chunk[0] = KIND_FILE_CHUNK
                        ByteBuffer.wrap(chunk, 1, 4).putInt(index)
                        System.arraycopy(buffer, 0, chunk, 5, read)
                        LanIo.writeFrame(output, crypto.seal(key, chunk))
                        sentBytes += read
                        onProgress(index, sentBytes, totalBytes)
                    }
                }
                LanIo.writeFrame(output, sealControl(key, LanControl.FileDone(index, digest.digest().toHex())))
            }
            LanIo.writeFrame(output, sealControl(key, LanControl.TransferDone))
            LanSendResult.Sent(sources.size, sentBytes)
        } catch (e: Exception) {
            LanSendResult.Failed(e.message ?: e::class.simpleName ?: "send failed")
        }
    }

    private fun sealControl(key: ByteArray, control: LanControl): ByteArray {
        val body = json.encodeToString(LanControl.serializer(), control).encodeToByteArray()
        val plaintext = ByteArray(1 + body.size)
        plaintext[0] = KIND_CONTROL
        System.arraycopy(body, 0, plaintext, 1, body.size)
        return crypto.seal(key, plaintext)
    }

    private fun openControl(key: ByteArray, blob: ByteArray): LanControl? {
        val plaintext = runCatching { crypto.open(key, blob) }.getOrNull() ?: return null
        if (plaintext.isEmpty() || plaintext[0] != KIND_CONTROL) return null
        return runCatching {
            json.decodeFromString(LanControl.serializer(), String(plaintext.copyOfRange(1, plaintext.size)))
        }.getOrNull()
    }

    /** Strips anything that could escape the target folder, then avoids clobbering an existing file. */
    private fun uniqueFile(directory: File, name: String): File {
        val raw = name.substringAfterLast('/').substringAfterLast('\\')
        val cleaned = buildString {
            for (ch in raw) append(if (ch in "<>:\"/\\|?*") '_' else ch)
        }.ifBlank { "file" }
        val safe = if (cleaned == "." || cleaned == "..") "file" else cleaned
        val dot = safe.lastIndexOf('.')
        var candidate = File(directory, safe)
        var counter = 1
        while (candidate.exists()) {
            val stem = if (dot > 0) safe.substring(0, dot) else safe
            val ext = if (dot > 0) safe.substring(dot) else ""
            candidate = File(directory, "$stem($counter)$ext")
            counter++
        }
        return candidate
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}