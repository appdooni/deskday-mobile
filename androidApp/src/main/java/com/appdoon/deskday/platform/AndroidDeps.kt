package com.appdoon.deskday.platform

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/** Android wiring of the shared app. */
class AndroidDeps(private val context: Context) : PlatformDeps {

    override val platformName: String = "Android"

    override val dataDirPath: String = context.filesDir.absolutePath

    override val files: FileStore = AndroidFileStore()
    override val signals: SignalSource = AndroidSignalSource(context)
    override val geofences: GeofenceRegistrar = AndroidGeofences(context)
    override val share: ShareService = AndroidShare(context)
    override val permissions: LocationPermissions = PermissionBridge
}

class AndroidFileStore : FileStore {
    override fun readText(path: String): String? =
        File(path).takeIf { it.exists() }?.readText()

    override fun writeText(path: String, content: String) {
        val file = File(path)
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(content)
        tmp.renameTo(file)
    }

    override fun delete(path: String) {
        File(path).delete()
    }
}

/**
 * Permission dialogs need an Activity; the current MainActivity registers
 * itself here. Without one (headless sample), requests complete as no-ops.
 */
object PermissionBridge : LocationPermissions {
    var requester: ((onComplete: () -> Unit) -> Unit)? = null

    override fun requestLocationPermissions(onComplete: () -> Unit) {
        requester?.invoke(onComplete) ?: onComplete()
    }
}

/** Writes the CSV into the cache export dir and opens the share sheet. */
class AndroidShare(private val context: Context) : ShareService {
    override fun shareCsv(fileName: String, content: String) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeText(content)
        val uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share report").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
