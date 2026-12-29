package es.jvbabi.clockme.feature.backup.ui

import es.jvbabi.clockme.data.backup.Backup
import es.jvbabi.clockme.data.backup.BackupCalendar
import es.jvbabi.clockme.domain.backup.DeviceCalendar

data class BackupUiState(
    /** A backup is being written, read or restored. */
    val isBusy: Boolean = false,
    /** The backup that was opened and waits for the user's confirmation. */
    val pendingRestore: PendingRestore? = null,
)

data class PendingRestore(
    val backup: Backup,
    /** The calendars of the backup found on this device, by their id in the backup. */
    val matches: Map<Long, DeviceCalendar>,
) {
    val missingCalendars: List<BackupCalendar>
        get() = backup.calendars.filter { it.id !in matches }

    /** Without any of its calendars, restoring would only delete what is there. */
    val canRestore: Boolean
        get() = backup.calendars.isEmpty() || matches.isNotEmpty()
}

sealed interface BackupAction {
    /** Writes a backup to the picked file. */
    data class Export(val uri: String) : BackupAction

    /** Reads the picked file, restoring it needs a [ConfirmRestore]. */
    data class Open(val uri: String) : BackupAction
    data object ConfirmRestore : BackupAction
    data object DismissRestore : BackupAction
}

enum class BackupEvent { EXPORTED, EXPORT_FAILED, RESTORED, RESTORE_FAILED, FILE_UNREADABLE, FILE_INVALID, FILE_TOO_NEW }
