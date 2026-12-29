package es.jvbabi.clockme.data.backup

import es.jvbabi.clockme.core.time.TimeProvider
import es.jvbabi.clockme.data.backup.local.BackupDao
import es.jvbabi.clockme.data.calendar.CalendarRepository
import es.jvbabi.clockme.data.calendar.local.ActiveCalendarEntity
import es.jvbabi.clockme.data.calendar.local.CalendarAccountEntity
import es.jvbabi.clockme.data.calendar.local.DailyCalendarMinutesEntity
import es.jvbabi.clockme.data.calendar.local.EventSegmentEntity
import es.jvbabi.clockme.data.group.local.CalendarGroupEntity
import kotlinx.coroutines.flow.first

class RoomBackupRepository(
    private val dao: BackupDao,
    private val calendarRepository: CalendarRepository,
    private val timeProvider: TimeProvider,
) : BackupRepository {

    override suspend fun createBackup(): Backup {
        val deviceAccounts = calendarRepository.observeAccounts().first()
        val stored = dao.readAll()

        val accountNames = stored.accounts.associate { it.id to it.name }
        val active = stored.calendars.map {
            BackupCalendar(
                id = it.id,
                accountId = it.accountId,
                accountName = accountNames[it.accountId].orEmpty(),
                name = it.name,
                color = it.color,
                active = true,
            )
        }
        // Of an inactive calendar only the id is stored, the device knows the rest
        val activeIds = active.map { it.id }.toSet()
        val inactiveGroupedIds = stored.groupMembers.map { it.calendarId }.toSet() - activeIds
        val inactive = deviceAccounts.flatMap { account ->
            account.calendars.filter { it.id in inactiveGroupedIds }.map {
                BackupCalendar(
                    id = it.id,
                    accountId = account.id,
                    accountName = account.name,
                    name = it.name,
                    color = it.color,
                    active = false,
                )
            }
        }
        val calendars = active + inactive
        val knownIds = calendars.map { it.id }.toSet()
        val members = stored.groupMembers.groupBy({ it.groupId }, { it.calendarId })

        return Backup(
            createdAt = timeProvider.now(),
            calendars = calendars,
            groups = stored.groups.map {
                BackupGroup(it.name, it.color, members[it.id].orEmpty().toSet() intersect knownIds)
            },
            events = stored.segments.map {
                BackupEvent(it.calendarId, it.eventId, it.date, it.start, it.end, it.title)
            },
        )
    }

    override suspend fun replaceAll(data: RestoredData) = dao.replaceAll(
        accounts = data.activeAccounts.map { CalendarAccountEntity(id = it.id, name = it.name) },
        calendars = data.activeAccounts.flatMap { account ->
            account.calendars.map { ActiveCalendarEntity(it.id, account.id, it.name, it.color) }
        },
        groups = data.groups.map { CalendarGroupEntity(name = it.name, color = it.color) to it.calendarIds },
        segments = data.segments.map {
            EventSegmentEntity(it.calendarId, it.eventId, it.date, it.start, it.end, it.title)
        },
        dailyMinutes = data.dailyMinutes.map { DailyCalendarMinutesEntity(it.calendarId, it.date, it.minutes) },
    )
}
