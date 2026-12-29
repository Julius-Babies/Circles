package es.jvbabi.clockme.feature.backup.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.jvbabi.clockme.data.backup.BackupFileStore
import es.jvbabi.clockme.data.backup.BackupFormatException
import es.jvbabi.clockme.data.backup.BackupRepository
import es.jvbabi.clockme.data.calendar.CalendarRepository
import es.jvbabi.clockme.domain.backup.RestoreBackupUseCase
import es.jvbabi.clockme.domain.backup.matchCalendars
import es.jvbabi.clockme.domain.calendar.SyncCalendarEventsUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BackupViewModel(
    private val backupRepository: BackupRepository,
    private val fileStore: BackupFileStore,
    private val calendarRepository: CalendarRepository,
    private val restoreBackup: RestoreBackupUseCase,
    private val syncCalendarEvents: SyncCalendarEventsUseCase,
) : ViewModel() {

    private val _events = Channel<BackupEvent>(Channel.BUFFERED)
    val events: Flow<BackupEvent> = _events.receiveAsFlow()

    private val _uiState = MutableStateFlow(BackupUiState())
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    fun onAction(action: BackupAction) {
        when (action) {
            is BackupAction.Export -> export(action.uri)
            is BackupAction.Open -> open(action.uri)
            BackupAction.ConfirmRestore -> restore()
            BackupAction.DismissRestore -> _uiState.update { it.copy(pendingRestore = null) }
        }
    }

    private fun export(uri: String) = launchBusy(onFailure = { BackupEvent.EXPORT_FAILED }) {
        fileStore.write(uri, backupRepository.createBackup())
        _events.send(BackupEvent.EXPORTED)
    }

    private fun open(uri: String) = launchBusy(
        onFailure = {
            when (it) {
                is BackupFormatException.Invalid -> BackupEvent.FILE_INVALID
                is BackupFormatException.TooNew -> BackupEvent.FILE_TOO_NEW
                else -> BackupEvent.FILE_UNREADABLE
            }
        },
    ) {
        val backup = fileStore.read(uri)
        val matches = matchCalendars(backup.calendars, calendarRepository.observeAccounts().first())
        _uiState.update { it.copy(pendingRestore = PendingRestore(backup, matches)) }
    }

    private fun restore() {
        val pending = _uiState.value.pendingRestore?.takeIf { it.canRestore } ?: return
        _uiState.update { it.copy(pendingRestore = null) }
        launchBusy(onFailure = { BackupEvent.RESTORE_FAILED }) {
            restoreBackup(pending.backup, pending.matches)
            _events.send(BackupEvent.RESTORED)
            syncSafely()
        }
    }

    /** The backup is restored by now; should this fail, the next sync brings the events up to date. */
    private suspend fun syncSafely() {
        try {
            syncCalendarEvents()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    private fun launchBusy(onFailure: (Exception) -> BackupEvent, block: suspend () -> Unit) {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(onFailure(e))
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }
}
