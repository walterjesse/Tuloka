package app.tuloka.core.lan

import app.tuloka.core.crypto.PassphraseKdf
import app.tuloka.core.crypto.StreamCrypto
import java.security.SecureRandom
import kotlin.io.encoding.Base64

/**
 * Turns the pairing PIN into an AES key and seals the frames that ride on it.
 *
 * The receiver shows a short PIN and never puts it on the wire. It publishes a random salt; both
 * sides run the PIN through PBKDF2 with that salt, so a passive eavesdropper who never sees the
 * PIN cannot read or forge a transfer. The salt is not secret - it only defeats precomputed
 * tables.
 *
 * Accepted limitation for the first release: a six-digit PIN has limited entropy, so an attacker
 * who captures the handshake could try PINs offline. PBKDF2's iteration count makes that slow and
 * transfers are short-lived, but this is not forward secrecy.
 */
class LanCrypto(
    private val kdf: PassphraseKdf = PassphraseKdf(),
    private val streamCrypto: StreamCrypto = StreamCrypto(),
    private val secureRandom: SecureRandom = SecureRandom()
) {

    fun newSalt(): ByteArray = kdf.newSalt()

    fun newPin(): String = buildString(LanProtocol.PIN_DIGITS) {
        repeat(LanProtocol.PIN_DIGITS) { append(('0' + secureRandom.nextInt(10))) }
    }

    fun deriveKey(pin: String, salt: ByteArray): ByteArray = kdf.deriveKey(pin.toCharArray(), salt)

    fun seal(key: ByteArray, plaintext: ByteArray): ByteArray = streamCrypto.encryptBytes(key, plaintext)

    fun open(key: ByteArray, blob: ByteArray): ByteArray = streamCrypto.decryptBytes(key, blob)

    companion object {
        fun encodeSalt(salt: ByteArray): String = Base64.encode(salt)

        fun decodeSalt(value: String): ByteArray = Base64.decode(value)
    }
}
