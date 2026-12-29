package es.jvbabi.clockme.domain.backup

import es.jvbabi.clockme.data.backup.Backup
import es.jvbabi.clockme.data.backup.BackupCalendar
import es.jvbabi.clockme.data.backup.BackupEvent
import es.jvbabi.clockme.data.backup.BackupGroup
import es.jvbabi.clockme.data.calendar.Calendar
import es.jvbabi.clockme.data.calendar.CalendarAccount
import es.jvbabi.clockme.data.calendar.DailyCalendarMinutes
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Instant

class RestoreBackupTest {

    private fun stored(id: Long, name: String, account: String = "dav/jane", active: Boolean = true) =
        BackupCalendar(id, account, account.substringAfter('/'), name, color = 0, active = active)

    private fun account(id: String, vararg calendars: Pair<Long, String>) =
        CalendarAccount(id, id.substringAfter('/'), calendars.map { (id, name) -> Calendar(id, name, color = 7) })

    private fun match(backup: List<BackupCalendar>, vararg accounts: CalendarAccount) =
        matchCalendars(backup, accounts.toList()).mapValues { it.value.calendar.id }

    @Test
    fun findsCalendarsByAccountAndNameNotById() {
        val backup = listOf(stored(1, "Work"), stored(2, "Uni"))
        assertEquals(mapOf(1L to 2L, 2L to 1L), match(backup, account("dav/jane", 1L to "Uni", 2L to "Work")))
    }

    @Test
    fun prefersTheSameAccountOverTheSameName() {
        val backup = listOf(stored(1, "Work"))
        assertEquals(mapOf(1L to 8L), match(backup, account("google/x", 1L to "Work"), account("dav/jane", 8L to "Work")))
    }

    @Test
    fun findsUniqueNameInAnotherAccount() {
        assertEquals(mapOf(1L to 5L), match(listOf(stored(1, "Work")), account("dav/new", 5L to "Work")))
    }

    @Test
    fun leavesOutMissingAndAmbiguousCalendars() {
        val backup = listOf(stored(1, "Work"), stored(2, "Gone"))
        assertEquals(emptyMap<Long, Long>(), match(backup, account("a/a", 5L to "Work"), account("b/b", 6L to "Work")))
    }

    @Test
    fun neverMatchesTwoCalendarsWithTheSameOne() {
        val backup = listOf(stored(1, "Work", "a/a"), stored(2, "Work", "b/b"))
        assertEquals(emptyMap<Long, Long>(), match(backup, account("c/c", 5L to "Work")))
    }

    @Test
    fun tellsCalendarsOfOneNameApartOnTheSameDevice() {
        val backup = listOf(stored(1, "Work"), stored(2, "Work"))
        assertEquals(mapOf(1L to 1L, 2L to 2L), match(backup, account("dav/jane", 1L to "Work", 2L to "Work")))
    }

    @Test
    fun translatesEverythingToTheCalendarsOfTheDevice() {
        val date = LocalDate(2020, 1, 1)
        fun event(calendarId: Long, id: Long, from: String, to: String) =
            BackupEvent(calendarId, id, date, Instant.parse("2020-01-01T${from}:00Z"), Instant.parse("2020-01-01T${to}:00Z"))
        val backup = Backup(
            createdAt = Instant.parse("2026-12-29T10:00:00Z"),
            calendars = listOf(stored(1, "Work"), stored(2, "Gone"), stored(3, "Inactive", active = false)),
            groups = listOf(BackupGroup("G", 4, setOf(1, 2, 3))),
            events = listOf(event(1, 1, "08:00", "10:00"), event(1, 2, "09:00", "11:00"), event(2, 3, "09:00", "10:00")),
        )
        val device = account("dav/jane", 11L to "Work", 13L to "Inactive")

        val data = backup.toRestoredData(matchCalendars(backup.calendars, listOf(device)))

        assertEquals(listOf(device.copy(calendars = listOf(Calendar(11, "Work", 7)))), data.activeAccounts)
        assertEquals(listOf(BackupGroup("G", 4, setOf(11, 13))), data.groups)
        assertEquals(listOf(11L to 1L, 11L to 2L), data.segments.map { it.calendarId to it.eventId })
        assertEquals(listOf(DailyCalendarMinutes(11, date, 180)), data.dailyMinutes)
    }
}
