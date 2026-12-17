package app.tuloka.core.lan

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.security.SecureRandom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class LanIoTest {

    @Test
    fun `a frame survives a write and read round trip`() {
        val out = ByteArrayOutputStream()
        LanIo.writeFrame(out, byteArrayOf(1, 2, 3, 4, 5))
        val input = ByteArrayInputStream(out.toByteArray())
        assertArrayEquals(byteArrayOf(1, 2, 3, 4, 5), LanIo.readFrame(input))
        assertNull("stream should be exhausted", LanIo.readFrame(input))
    }

    @Test
    fun `several frames read back in order`() {
        val out = ByteArrayOutputStream()
        LanIo.writeFrame(out, byteArrayOf(9))
        LanIo.writeFrame(out, byteArrayOf(8, 7))
        LanIo.writeFrame(out, ByteArray(0))
        val input = ByteArrayInputStream(out.toByteArray())
        assertArrayEquals(byteArrayOf(9), LanIo.readFrame(input))
        assertArrayEquals(byteArrayOf(8, 7), LanIo.readFrame(input))
        assertArrayEquals(ByteArray(0), LanIo.readFrame(input))
        assertNull(LanIo.readFrame(input))
    }

    @Test
    fun `a truncated frame body is an error not a clean end`() {
        val out = ByteArrayOutputStream()
        LanIo.writeFrame(out, byteArrayOf(1, 2, 3, 4, 5))
        val truncated = out.toByteArray().copyOf(3)
        val input = ByteArrayInputStream(truncated)
        try {
            LanIo.readFrame(input)
            fail("expected EOFException")
        } catch (e: EOFException) {
            // expected
        }
    }
}

class LanCryptoTest {

    private val crypto = LanCrypto()

    @Test
    fun `a generated pin has the right shape`() {
        repeat(20) {
            val pin = crypto.newPin()
            assertEquals(LanProtocol.PIN_DIGITS, pin.length)
            assertTrue("pin must be digits: $pin", pin.all { it in '0'..'9' })
        }
    }

    @Test
    fun `the same pin and salt always derive the same key`() {
        val salt = crypto.newSalt()
        val a = crypto.deriveKey("123456", salt)
        val b = crypto.deriveKey("123456", salt)
        assertArrayEquals(a, b)
        assertEquals(32, a.size)
    }

    @Test
    fun `a different salt or pin derives a different key`() {
        val salt = crypto.newSalt()
        val base = crypto.deriveKey("123456", salt)
        assertNotEquals(base.toList(), crypto.deriveKey("654321", salt).toList())
        assertNotEquals(base.toList(), crypto.deriveKey("123456", crypto.newSalt()).toList())
    }

    @Test
    fun `sealing and opening round trips`() {
        val key = crypto.deriveKey("123456", crypto.newSalt())
        val plaintext = "tuloka lan payload".encodeToByteArray()
        val sealed = crypto.seal(key, plaintext)
        assertArrayEquals(plaintext, crypto.open(key, sealed))
    }

    @Test
    fun `opening with the wrong key fails`() {
        val salt = crypto.newSalt()
        val sealed = crypto.seal(crypto.deriveKey("111111", salt), byteArrayOf(1, 2, 3))
        try {
            crypto.open(crypto.deriveKey("222222", salt), sealed)
            fail("expected the wrong key to be rejected")
        } catch (e: Exception) {
            // GCM authentication failure is expected
        }
    }

    @Test
    fun `salt encoding survives base64`() {
        val salt = SecureRandom().let { ByteArray(16).also(it::nextBytes) }
        assertArrayEquals(salt, LanCrypto.decodeSalt(LanCrypto.encodeSalt(salt)))
    }
}