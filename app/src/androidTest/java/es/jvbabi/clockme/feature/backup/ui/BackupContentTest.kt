package es.jvbabi.clockme.feature.backup.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import es.jvbabi.clockme.R
import es.jvbabi.clockme.data.backup.Backup
import es.jvbabi.clockme.data.backup.BackupCalendar
import es.jvbabi.clockme.data.calendar.Calendar
import es.jvbabi.clockme.data.calendar.CalendarAccount
import es.jvbabi.clockme.domain.backup.DeviceCalendar
import es.jvbabi.clockme.ui.theme.CirclesTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Instant

@RunWith(AndroidJUnit4::class)
class BackupContentTest {

    @get:Rule
    val compose = createComposeRule()

    private fun string(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private val work = BackupCalendar(1, "dav/jane", "jane", "Work", 0, active = true)
    private val uni = BackupCalendar(2, "dav/jane", "jane", "Uni", 0, active = true)
    private val backup = Backup(Instant.parse("2026-12-29T10:00:00Z"), listOf(work, uni), emptyList(), emptyList())
    private val clicks = mutableListOf<Any>()

    private fun setContent(state: BackupUiState) = compose.setContent {
        CirclesTheme(dynamicColor = false) {
            BackupContent(state, onExport = { clicks += "export" }, onImport = { clicks += "import" }, onAction = { clicks += it })
        }
    }

    @Test
    fun offersExportAndImport() {
        setContent(BackupUiState())
        compose.onNodeWithText(string(R.string.backup_export)).performClick()
        compose.onNodeWithText(string(R.string.backup_import)).performClick()
        assertEquals(listOf<Any>("export", "import"), clicks)
    }

    @Test
    fun namesMissingCalendarsBeforeRestoring() {
        val found = DeviceCalendar(CalendarAccount("dav/jane", "jane", emptyList()), Calendar(8, "Work", 0))
        setContent(BackupUiState(pendingRestore = PendingRestore(backup, mapOf(work.id to found))))

        compose.onNodeWithText("• Uni (jane)").assertIsDisplayed()
        compose.onNodeWithText(string(R.string.backup_restore_confirm)).performClick()
        assertEquals(listOf<Any>(BackupAction.ConfirmRestore), clicks)
    }

    @Test
    fun cantRestoreWithoutAnyCalendar() {
        setContent(BackupUiState(pendingRestore = PendingRestore(backup, emptyMap())))
        compose.onNodeWithText(string(R.string.backup_restore_confirm)).assertIsNotEnabled()
    }
}
