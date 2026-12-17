package app.tuloka.core.lan

import java.io.InputStream

/**
 * A local file the sender offers over LAN. The engine only needs a name, a size and a stream, so
 * desktop can hand it a [java.io.File] and Android can hand it a content-URI-backed stream.
 */
interface LanSourceFile {
    val name: String
    val sizeBytes: Long
    fun openStream(): InputStream
}
