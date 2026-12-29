package es.jvbabi.clockme.data.backup

import es.jvbabi.clockme.data.calendar.CalendarAccount
import es.jvbabi.clockme.data.calendar.DailyCalendarMinutes
import es.jvbabi.clockme.data.calendar.EventSegment

/** Reads and replaces all data of the app at once. */
interface BackupRepository {

    suspend fun createBackup(): Backup

    /** Replaces everything stored with [data], completely or (if it fails) not at all. */
    suspend fun replaceAll(data: RestoredData)
}

/** The content of a [Backup] with the calendar ids of this device. */
data class RestoredData(
    /** The active calendars, by account. */
    val activeAccounts: List<CalendarAccount>,
    val groups: List<BackupGroup>,
    val segments: List<EventSegment>,
    val dailyMinutes: List<DailyCalendarMinutes>,
)
