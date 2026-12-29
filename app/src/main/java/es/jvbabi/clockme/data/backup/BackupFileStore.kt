package es.jvbabi.clockme.data.backup

import android.content.Context
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/** Backup files at the content URIs the user picked. */
interface BackupFileStore {

    suspend fun write(uri: String, backup: Backup)

    /** @throws BackupFormatException if the file is no backup this version can read */
    suspend fun read(uri: String): Backup
}

class ContentBackupFileStore(private val context: Context) : BackupFileStore {

    override suspend fun write(uri: String, backup: Backup) = withContext(Dispatchers.IO) {
        // Truncates, so nothing is left of a longer file that gets replaced
        val output = context.contentResolver.openOutputStream(uri.toUri(), "wt")
            ?: throw IOException("Can't write the backup")
        output.buffered().use { BackupJson.write(backup, it) }
    }

    override suspend fun read(uri: String): Backup = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(uri.toUri())
            ?: throw IOException("Can't read the backup")
        input.buffered().use { BackupJson.read(it) }
    }
}
