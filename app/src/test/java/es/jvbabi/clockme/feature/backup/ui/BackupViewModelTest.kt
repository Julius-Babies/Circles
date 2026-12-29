package es.jvbabi.clockme.feature.backup.ui

import es.jvbabi.clockme.data.backup.Backup
import es.jvbabi.clockme.data.backup.BackupCalendar
import es.jvbabi.clockme.data.backup.BackupFileStore
import es.jvbabi.clockme.data.backup.BackupFormatException
import es.jvbabi.clockme.data.backup.BackupRepository
import es.jvbabi.clockme.data.backup.RestoredData
import es.jvbabi.clockme.data.calendar.Calendar
import es.jvbabi.clockme.data.calendar.CalendarAccount
import es.jvbabi.clockme.domain.backup.RestoreBackupUseCase
import es.jvbabi.clockme.domain.calendar.SyncCalendarEventsUseCase
import es.jvbabi.clockme.testing.FakeCalendarRepository
import es.jvbabi.clockme.testing.FakeKeyValueRepository
import es.jvbabi.clockme.testing.MainDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import kotlin.time.Instant

class BackupViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val work = BackupCalendar(1, "dav/jane", "jane", "Work", 0, active = true)
    private val backup = Backup(Instant.parse("2026-12-29T10:00:00Z"), listOf(work), emptyList(), emptyList())

    private val files = mutableMapOf<String, Backup>()
    private var fileError: Exception? = null
    private val fileStore = object : BackupFileStore {
        override suspend fun write(uri: String, backup: Backup) {
            fileError?.let { throw it }
            files[uri] = backup
        }

        override suspend fun read(uri: String): Backup {
            fileError?.let { throw it }
            return files.getValue(uri)
        }
    }

    private var restored: RestoredData? = null
    private var restoreError: Exception? = null
    private val backupRepository = object : BackupRepository {
        override suspend fun createBackup() = backup
        override suspend fun replaceAll(data: RestoredData) {
            restoreError?.let { throw it }
            restored = data
        }
    }

    private val calendarRepository = FakeCalendarRepository(
        listOf(CalendarAccount("dav/jane", "jane", listOf(Calendar(8, "Work", 0)))),
    )
    private val viewModel = BackupViewModel(
        backupRepository,
        fileStore,
        calendarRepository,
        RestoreBackupUseCase(backupRepository),
        SyncCalendarEventsUseCase(calendarRepository, FakeKeyValueRepository()),
    )

    @Test
    fun exportsToThePickedFile() = runTest {
        viewModel.onAction(BackupAction.Export("file"))

        assertEquals(backup, files["file"])
        assertEquals(BackupEvent.EXPORTED, viewModel.events.first())
        assertFalse(viewModel.uiState.value.isBusy)
    }

    @Test
    fun restoresOnlyAfterConfirmation() = runTest {
        files["file"] = backup
        viewModel.onAction(BackupAction.Open("file"))

        assertEquals(emptyList<BackupCalendar>(), viewModel.uiState.value.pendingRestore!!.missingCalendars)
        assertNull(restored)

        viewModel.onAction(BackupAction.ConfirmRestore)
        assertEquals(listOf(8L), restored!!.activeAccounts.flatMap { it.calendars }.map { it.id })
        assertNull(viewModel.uiState.value.pendingRestore)
        assertEquals(BackupEvent.RESTORED, viewModel.events.first())
    }

    @Test
    fun dismissingChangesNothing() = runTest {
        files["file"] = backup
        viewModel.onAction(BackupAction.Open("file"))
        viewModel.onAction(BackupAction.DismissRestore)
        viewModel.onAction(BackupAction.ConfirmRestore)

        assertNull(restored)
    }

    @Test
    fun cantRestoreWithoutAnyOfTheCalendars() = runTest {
        calendarRepository.accounts.value = emptyList()
        files["file"] = backup
        viewModel.onAction(BackupAction.Open("file"))

        val pending = viewModel.uiState.value.pendingRestore!!
        assertEquals(listOf(work), pending.missingCalendars)
        assertFalse(pending.canRestore)
        viewModel.onAction(BackupAction.ConfirmRestore)
        assertNull(restored)
    }

    @Test
    fun reportsFailures() = runTest {
        mapOf(
            BackupFormatException.Invalid() to BackupEvent.FILE_INVALID,
            BackupFormatException.TooNew(2) to BackupEvent.FILE_TOO_NEW,
            IOException() to BackupEvent.FILE_UNREADABLE,
        ).forEach { (error, event) ->
            fileError = error
            viewModel.onAction(BackupAction.Open("file"))
            assertEquals(event, viewModel.events.first())
        }
        viewModel.onAction(BackupAction.Export("file"))
        assertEquals(BackupEvent.EXPORT_FAILED, viewModel.events.first())

        fileError = null
        restoreError = IOException()
        files["file"] = backup
        viewModel.onAction(BackupAction.Open("file"))
        viewModel.onAction(BackupAction.ConfirmRestore)
        assertEquals(BackupEvent.RESTORE_FAILED, viewModel.events.first())
        assertTrue(!viewModel.uiState.value.isBusy)
    }
}
