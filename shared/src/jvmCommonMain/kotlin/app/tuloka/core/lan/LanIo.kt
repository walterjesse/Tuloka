package app.tuloka.core.lan

import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer

/** Length-prefixed framing over a byte stream. */
object LanIo {

    private const val LENGTH_BYTES = 4
    private const val MAX_FRAME = 16 * 1024 * 1024

    fun writeFrame(out: OutputStream, body: ByteArray) {
        require(body.size <= MAX_FRAME) { "frame too large" }
        out.write(ByteBuffer.allocate(LENGTH_BYTES).putInt(body.size).array())
        out.write(body)
        out.flush()
    }

    /** Reads one frame, or null at a clean end of stream. */
    fun readFrame(input: InputStream): ByteArray? {
        val header = readN(input, LENGTH_BYTES) ?: return null
        val size = ByteBuffer.wrap(header).int
        require(size in 0..MAX_FRAME) { "invalid frame size $size" }
        if (size == 0) return ByteArray(0)
        return readN(input, size) ?: throw EOFException("truncated frame")
    }

    private fun readN(input: InputStream, count: Int): ByteArray? {
        val buffer = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(buffer, offset, count - offset)
            if (read == -1) {
                if (offset == 0) return null
                throw EOFException("truncated frame body")
            }
            offset += read
        }
        return buffer
    }
}
