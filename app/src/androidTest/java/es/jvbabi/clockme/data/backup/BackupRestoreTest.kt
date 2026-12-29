package es.jvbabi.clockme.data.backup

import androidx.core.net.toUri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import es.jvbabi.clockme.data.calendar.Calendar
import es.jvbabi.clockme.data.calendar.CalendarAccount
import es.jvbabi.clockme.data.calendar.CalendarRepository
import es.jvbabi.clockme.data.calendar.DailyCalendarMinutes
import es.jvbabi.clockme.data.calendar.EventSegment
import es.jvbabi.clockme.data.group.CalendarGroupRepository
import es.jvbabi.clockme.domain.backup.RestoreBackupUseCase
import es.jvbabi.clockme.domain.backup.matchCalendars
import es.jvbabi.clockme.domain.calendar.SyncCalendarEventsUseCase
import es.jvbabi.clockme.testing.CalendarProviderFixture
import es.jvbabi.clockme.testing.CalendarProviderFixture.Companion.ACCOUNT_A
import es.jvbabi.clockme.testing.CalendarProviderFixture.Companion.ACCOUNT_TYPE
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import java.io.File
import kotlin.time.Instant

/** Exports to a real file and restores it after the calendars got new ids, as on a new phone. */
@RunWith(AndroidJUnit4::class)
class BackupRestoreTest {

    private val fixture = CalendarProviderFixture()
    private val koin get() = GlobalContext.get()
    private val calendars: CalendarRepository by lazy { koin.get() }
    private val groups: CalendarGroupRepository by lazy { koin.get() }
    private val backups: BackupRepository by lazy { koin.get() }
    private val files: BackupFileStore by lazy { koin.get() }

    private val account = CalendarAccount("$ACCOUNT_TYPE/$ACCOUNT_A", ACCOUNT_A, emptyList())
    private val day = LocalDate(2020, 3, 1)

    @Before
    fun setUp() {
        fixture.deleteAll()
        fixture.grantPermission()
    }

    @After
    fun tearDown() = fixture.deleteAll()

    private fun segment(calendarId: Long) = EventSegment(
        calendarId, 5, day, Instant.parse("2020-03-01T08:00:00Z"), Instant.parse("2020-03-01T09:30:00Z"), "Old lecture",
    )

    @Test
    fun movesEverythingToTheNewCalendarIds() = runBlocking {
        val oldWork = fixture.insertCalendar(ACCOUNT_A, "Work", 1)
        val oldHobby = fixture.insertCalendar(ACCOUNT_A, "Hobby", 2)
        calendars.setCalendarActive(account, Calendar(oldWork, "Work", 1), active = true)
        calendars.replaceEventData(oldWork, day, day, listOf(segment(oldWork)), listOf(DailyCalendarMinutes(oldWork, day, 90)))
        groups.createGroup("Uni", 3, setOf(oldWork, oldHobby))

        val file = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "backup.json")
        file.writeText("x".repeat(100_000)) // a longer file gets replaced
        files.write(file.toUri().toString(), backups.createBackup())

        // The new phone: same calendars with other ids, and other data in the app
        fixture.deleteAll()
        val newHobby = fixture.insertCalendar(ACCOUNT_A, "Hobby", 2)
        val newWork = fixture.insertCalendar(ACCOUNT_A, "Work", 1)
        assertNotEquals(oldWork, newWork)
        // The provider may reuse ids, then the old one of Work now belongs to Hobby
        calendars.syncActiveCalendars()
        groups.createGroup("Replaced", null, setOf(newHobby))

        val backup = files.read(file.toUri().toString())
        RestoreBackupUseCase(backups)(backup, matchCalendars(backup.calendars, calendars.observeAccounts().first()))

        fun assertRestored() = runBlocking {
            assertEquals(listOf(newWork), calendars.getActiveCalendarIds())
            assertEquals(listOf(segment(newWork)), calendars.observeEventSegments().first())
            assertEquals(listOf(DailyCalendarMinutes(newWork, day, 90)), calendars.observeDailyMinutes().first())
            val group = groups.observeGroups().first().single()
            assertEquals(Triple("Uni", 3, setOf(newWork, newHobby)), Triple(group.name, group.color, group.calendarIds))
        }
        assertRestored()

        // Neither aligning with the device nor syncing drops the old history
        calendars.syncActiveCalendars()
        koin.get<SyncCalendarEventsUseCase>()()
        assertRestored()
    }
}
