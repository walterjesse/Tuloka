package app.tuloka.di

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import app.tuloka.core.lan.LanSourceFile
import app.tuloka.core.lan.LanTransferManager
import app.tuloka.presentation.platform.FileLanSourceFile
import app.tuloka.presentation.platform.LanIdentity
import app.tuloka.presentation.platform.LanSourceResolver
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

private class AndroidContentLanSourceFile(
    private val context: Context,
    private val uri: Uri,
    override val name: String,
    override val sizeBytes: Long
) : LanSourceFile {
    override fun openStream() =
        context.contentResolver.openInputStream(uri) ?: error("Cannot open $name")
}

val lanModule = module {
    single<LanIdentity> {
        val context = androidContext()
        val prefs = context.getSharedPreferences("lan_identity", Context.MODE_PRIVATE)
        var id = prefs.getString("device_id", null)
        if (id.isNullOrBlank()) {
            id = UUID.randomUUID().toString()
            prefs.edit().putString("device_id", id).apply()
        }
        val name = listOf(Build.MANUFACTURER, Build.MODEL)
            .filter { !it.isNullOrBlank() }
            .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
            .ifBlank { "Android device" }
        LanIdentity(id, name)
    }
    single {
        val identity = get<LanIdentity>()
        LanTransferManager(
            deviceId = identity.deviceId,
            deviceName = identity.deviceName,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        )
    }
    single<LanSourceResolver> {
        val context = androidContext()
        LanSourceResolver { references ->
            references.mapNotNull { ref ->
                runCatching {
                    if (ref.startsWith("content://")) {
                        val uri = Uri.parse(ref)
                        var name = "file"
                        var size = 0L
                        context.contentResolver.query(
                            uri,
                            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                            null,
                            null,
                            null
                        )?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                                    name = cursor.getString(nameIndex) ?: name
                                }
                                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                                    size = cursor.getLong(sizeIndex)
                                }
                            }
                        }
                        AndroidContentLanSourceFile(context, uri, name, size)
                    } else {
                        val file = File(ref)
                        if (file.isFile) FileLanSourceFile(file) else null
                    }
                }.getOrNull()
            }
        }
    }
}