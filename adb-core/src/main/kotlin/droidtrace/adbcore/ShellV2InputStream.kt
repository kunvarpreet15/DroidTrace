package droidtrace.adbcore

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream

/** Demultiplex shell v2 before decoding UTF-8. A character or line can span packets. */
internal class ShellV2InputStream(
    private val input: DataInputStream,
    private val streaming: Boolean,
) : InputStream() {
    private val errors = ByteArrayOutputStream()
    private var remaining = 0
    var exitCode: Int? = null
        private set

    fun stderr(): String = errors.toString(Charsets.UTF_8)

    override fun read(): Int {
        val byte = ByteArray(1)
        return if (read(byte) == -1) -1 else byte[0].toInt() and 0xff
    }

    override fun read(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int {
        java.util.Objects.checkFromIndexSize(offset, length, buffer.size)
        if (length == 0) return 0
        while (remaining == 0) {
            if (exitCode != null) return -1
            val id = input.readUnsignedByte()
            val size = Integer.reverseBytes(input.readInt())
            if (size !in 0..MAX_PACKET) throw IOException("Invalid shell v2 packet size: $size")
            when (id) {
                STDOUT -> {
                    remaining = size
                }

                STDERR -> {
                    readErrors(size)
                }

                EXIT -> {
                    if (size != 1) throw IOException("Invalid shell v2 exit packet")
                    exitCode = input.readUnsignedByte()
                }

                else -> {
                    throw IOException("Unexpected shell v2 packet ID: $id")
                }
            }
        }
        val count = minOf(remaining, length)
        input.readFully(buffer, offset, count)
        remaining -= count
        return count
    }

    private fun readErrors(size: Int) {
        // Only retain a bounded diagnostic excerpt during long-running streams.
        val keep = if (streaming) minOf(size, 4096 - errors.size()) else size
        errors.write(ByteArray(keep).also { input.readFully(it) })
        input.skipNBytes((size - keep).toLong())
    }

    private companion object {
        const val STDOUT = 1
        const val STDERR = 2
        const val EXIT = 3
        const val MAX_PACKET = 1024 * 1024
    }
}
