package es.jvbabi.clockme.domain.backup

import es.jvbabi.clockme.data.backup.Backup
import es.jvbabi.clockme.data.backup.BackupRepository
import es.jvbabi.clockme.data.backup.RestoredData
import es.jvbabi.clockme.data.calendar.EventSegment
import es.jvbabi.clockme.domain.calendar.minutesPerCalendarAndDay

/**
 * Replaces all data of the app with a backup. Calendars without a match on this device (see
 * [matchCalendars]) are left out together with their events; name and color come from the device.
 */
class RestoreBackupUseCase(private val backupRepository: BackupRepository) {

    suspend operator fun invoke(backup: Backup, matches: Map<Long, DeviceCalendar>) =
        backupRepository.replaceAll(backup.toRestoredData(matches))
}

internal fun Backup.toRestoredData(matches: Map<Long, DeviceCalendar>): RestoredData {
    val active = calendars.filter { it.active }.mapNotNull { calendar -> matches[calendar.id]?.let { calendar.id to it } }.toMap()
    val segments = events.mapNotNull { event ->
        val calendarId = active[event.calendarId]?.calendar?.id ?: return@mapNotNull null
        EventSegment(calendarId, event.eventId, event.date, event.start, event.end, event.title)
    }
    return RestoredData(
        activeAccounts = active.values
            .groupBy({ it.account }, { it.calendar })
            .map { (account, calendars) -> account.copy(calendars = calendars) },
        groups = groups.map { group ->
            group.copy(calendarIds = group.calendarIds.mapNotNull { matches[it]?.calendar?.id }.toSet())
        },
        segments = segments,
        dailyMinutes = segments.minutesPerCalendarAndDay(),
    )
}
