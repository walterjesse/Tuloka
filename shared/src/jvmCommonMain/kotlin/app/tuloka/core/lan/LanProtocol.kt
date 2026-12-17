package app.tuloka.core.lan

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Wire format for Tuloka's local-network transfer.
 *
 * A receiver listens on a fixed TCP port and announces itself over UDP. The sender connects, the
 * two agree an AES key from the PIN the receiver is showing, and every message after that is
 * sealed. Files travel as length-prefixed chunks; the receiver checks each file's SHA-256 before
 * keeping it.
 */
object LanProtocol {

    /** Bumped whenever the framing or a message shape changes in a way old peers cannot read. */
    const val VERSION = 1

    /** Fixed TCP port so a manual-IP transfer needs only an address, never a port number. */
    const val DEFAULT_TCP_PORT = 45678

    /** UDP port used for presence probes and replies. */
    const val DEFAULT_UDP_PORT = 45677

    /** Plaintext bytes carried by one encrypted file chunk. */
    const val CHUNK_SIZE = 256 * 1024

    /** Digits in the pairing PIN the receiver displays. */
    const val PIN_DIGITS = 6

    /** First plaintext byte of a sealed frame whose payload is a JSON [LanControl]. */
    const val KIND_CONTROL: Byte = 0

    /** First plaintext byte of a sealed frame whose payload is a binary [fileIndex + bytes]. */
    const val KIND_FILE_CHUNK: Byte = 1
}

/** Sent by the receiver in the clear so the sender can derive the same key from the PIN. */
@Serializable
data class LanHello(
    val version: Int,
    val salt: String,
    val deviceId: String,
    val deviceName: String
)

/** One file the sender offers, described before any bytes move. */
@Serializable
data class LanFileEntry(
    val name: String,
    val sizeBytes: Long
)

/** Control messages, exchanged inside sealed frames after the key is agreed. */
@Serializable
sealed interface LanControl {

    @Serializable
    @SerialName("manifest")
    data class Manifest(val files: List<LanFileEntry>) : LanControl

    @Serializable
    @SerialName("accept")
    data class Accept(val accepted: Boolean, val reason: String = "") : LanControl

    @Serializable
    @SerialName("file_done")
    data class FileDone(val fileIndex: Int, val sha256: String) : LanControl

    @Serializable
    @SerialName("transfer_done")
    data object TransferDone : LanControl

    @Serializable
    @SerialName("cancel")
    data object Cancel : LanControl

    @Serializable
    @SerialName("error")
    data class Failure(val message: String) : LanControl
}
