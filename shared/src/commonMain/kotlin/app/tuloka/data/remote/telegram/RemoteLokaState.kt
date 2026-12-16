package app.tuloka.data.remote.telegram

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The shared Loka's access rules, stored as a small mergeable register per role, permission and
 * folder exception. Each register carries a logical clock and the device that wrote it, so
 * concurrent edits on two devices merge instead of one whole document overwriting the other, and
 * clock skew between devices does not decide which edit wins.
 */
@Serializable
data class RemoteLokaState(
    @SerialName("v") val version: Int = VERSION,
    @SerialName("e") val entries: List<RemoteAclEntry> = emptyList()
) {

    @Serializable
    data class RemoteAclEntry(
        @SerialName("k") val key: String,
        @SerialName("v") val value: String? = null,
        @SerialName("t") val clock: Long = 0,
        @SerialName("d") val device: String = ""
    ) {
        /** Higher logical clock wins; the device id breaks ties deterministically. */
        fun beats(other: RemoteAclEntry): Boolean = when {
            clock != other.clock -> clock > other.clock
            device != other.device -> device > other.device
            else -> false
        }
    }

    companion object {
        const val VERSION = 2
        const val FILE_NAME = "tuloka.access.json"
        const val MARKER = "#tuloka-access"
    }
}
