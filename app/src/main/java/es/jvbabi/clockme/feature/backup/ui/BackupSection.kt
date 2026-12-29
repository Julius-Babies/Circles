package es.jvbabi.clockme.feature.backup.ui

import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.phosphor.icons.PhIcons
import com.phosphor.icons.regular.DownloadSimple
import com.phosphor.icons.regular.UploadSimple
import es.jvbabi.clockme.R
import es.jvbabi.clockme.core.ui.ObserveAsEvents
import es.jvbabi.clockme.ui.theme.CirclesTheme
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.koin.androidx.compose.koinViewModel
import kotlin.time.Clock

private const val BACKUP_MIME_TYPE = "application/json"

/** Exports all data to a file and restores it from one, part of the settings. */
@Composable
fun BackupSection(modifier: Modifier = Modifier, viewModel: BackupViewModel = koinViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    ObserveAsEvents(viewModel.events) { event ->
        Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE),
    ) { uri -> if (uri != null) viewModel.onAction(BackupAction.Export(uri.toString())) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) viewModel.onAction(BackupAction.Open(uri.toString())) }

    BackupContent(
        uiState = uiState,
        onExport = {
            val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
            exportLauncher.launch("Circles-Backup_$today.json")
        },
        // Any type: many file apps don't know a JSON file as such after it was copied around
        onImport = { importLauncher.launch(arrayOf("*/*")) },
        onAction = viewModel::onAction,
        modifier = modifier,
    )
}

private val BackupEvent.message: Int
    get() = when (this) {
        BackupEvent.EXPORTED -> R.string.backup_exported
        BackupEvent.EXPORT_FAILED -> R.string.backup_export_failed
        BackupEvent.RESTORED -> R.string.backup_restored
        BackupEvent.RESTORE_FAILED -> R.string.backup_restore_failed
        BackupEvent.FILE_UNREADABLE -> R.string.backup_file_unreadable
        BackupEvent.FILE_INVALID -> R.string.backup_file_invalid
        BackupEvent.FILE_TOO_NEW -> R.string.backup_file_too_new
    }

@Composable
internal fun BackupContent(
    uiState: BackupUiState,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onAction: (BackupAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 32.dp),
    ) {
        Text(stringResource(R.string.backup_title), style = MaterialTheme.typography.headlineSmall)
        Text(
            text = stringResource(R.string.backup_description),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            BackupButton(R.string.backup_export, PhIcons.Regular.UploadSimple, !uiState.isBusy, onExport, Modifier.weight(1f))
            BackupButton(R.string.backup_import, PhIcons.Regular.DownloadSimple, !uiState.isBusy, onImport, Modifier.weight(1f))
        }
    }

    uiState.pendingRestore?.let { RestoreDialog(it, onAction) }
}

@Composable
private fun BackupButton(label: Int, icon: ImageVector, enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = modifier) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(stringResource(label), modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun RestoreDialog(pending: PendingRestore, onAction: (BackupAction) -> Unit) {
    val backup = pending.backup
    val missing = pending.missingCalendars
    val createdAt = DateUtils.formatDateTime(
        LocalContext.current,
        backup.createdAt.toEpochMilliseconds(),
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_SHOW_TIME,
    )
    AlertDialog(
        onDismissRequest = { onAction(BackupAction.DismissRestore) },
        title = { Text(stringResource(R.string.backup_restore_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                Text(stringResource(R.string.backup_restore_created, createdAt))
                Text(
                    listOf(
                        pluralStringResource(R.plurals.backup_calendar_count, backup.calendars.size, backup.calendars.size),
                        pluralStringResource(R.plurals.backup_group_count, backup.groups.size, backup.groups.size),
                    ).joinToString(" · "),
                )
                if (missing.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.backup_restore_missing),
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(missing.joinToString("\n") { "• ${it.name} (${it.accountName})" })
                    Text(stringResource(R.string.backup_restore_missing_hint))
                }
                if (pending.canRestore) Text(stringResource(R.string.backup_restore_warning))
            }
        },
        confirmButton = {
            TextButton(onClick = { onAction(BackupAction.ConfirmRestore) }, enabled = pending.canRestore) {
                Text(stringResource(R.string.backup_restore_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = { onAction(BackupAction.DismissRestore) }) {
                Text(stringResource(R.string.dialog_cancel))
            }
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun BackupContentPreview() {
    CirclesTheme {
        BackupContent(BackupUiState(), onExport = {}, onImport = {}, onAction = {})
    }
}
