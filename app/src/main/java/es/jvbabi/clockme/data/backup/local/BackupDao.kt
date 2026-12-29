package es.jvbabi.clockme.data.backup.local

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import es.jvbabi.clockme.data.calendar.local.ActiveCalendarEntity
import es.jvbabi.clockme.data.calendar.local.CalendarAccountEntity
import es.jvbabi.clockme.data.calendar.local.DailyCalendarMinutesEntity
import es.jvbabi.clockme.data.calendar.local.EventSegmentEntity
import es.jvbabi.clockme.data.group.local.CalendarGroupEntity
import es.jvbabi.clockme.data.group.local.CalendarGroupMemberEntity

/** The stored tables a backup consists of. */
data class StoredData(
    val accounts: List<CalendarAccountEntity>,
    val calendars: List<ActiveCalendarEntity>,
    val groups: List<CalendarGroupEntity>,
    val groupMembers: List<CalendarGroupMemberEntity>,
    val segments: List<EventSegmentEntity>,
)

@Dao
interface BackupDao {

    @Query("SELECT * FROM calendar_account ORDER BY name")
    suspend fun getAccounts(): List<CalendarAccountEntity>

    @Query("SELECT * FROM active_calendar ORDER BY name")
    suspend fun getCalendars(): List<ActiveCalendarEntity>

    @Query("SELECT * FROM calendar_group ORDER BY id")
    suspend fun getGroups(): List<CalendarGroupEntity>

    @Query("SELECT * FROM calendar_group_member")
    suspend fun getGroupMembers(): List<CalendarGroupMemberEntity>

    @Query("SELECT * FROM event_segment ORDER BY start_time")
    suspend fun getSegments(): List<EventSegmentEntity>

    @Query("DELETE FROM calendar_account")
    suspend fun deleteAccounts()

    @Query("DELETE FROM active_calendar")
    suspend fun deleteCalendars()

    @Query("DELETE FROM calendar_group")
    suspend fun deleteGroups()

    @Query("DELETE FROM calendar_group_member")
    suspend fun deleteGroupMembers()

    @Query("DELETE FROM event_segment")
    suspend fun deleteSegments()

    @Query("DELETE FROM daily_calendar_minutes")
    suspend fun deleteDailyMinutes()

    @Upsert
    suspend fun insertAccounts(accounts: List<CalendarAccountEntity>)

    @Upsert
    suspend fun insertCalendars(calendars: List<ActiveCalendarEntity>)

    @Insert
    suspend fun insertGroup(group: CalendarGroupEntity): Long

    @Upsert
    suspend fun insertGroupMembers(members: List<CalendarGroupMemberEntity>)

    @Upsert
    suspend fun insertSegments(segments: List<EventSegmentEntity>)

    @Upsert
    suspend fun insertDailyMinutes(minutes: List<DailyCalendarMinutesEntity>)

    /** All tables in the same state, even while a sync is writing. */
    @Transaction
    suspend fun readAll() = StoredData(
        accounts = getAccounts(),
        calendars = getCalendars(),
        groups = getGroups(),
        groupMembers = getGroupMembers(),
        segments = getSegments(),
    )

    /** @param groups each group with the ids of its calendars */
    @Transaction
    suspend fun replaceAll(
        accounts: List<CalendarAccountEntity>,
        calendars: List<ActiveCalendarEntity>,
        groups: List<Pair<CalendarGroupEntity, Set<Long>>>,
        segments: List<EventSegmentEntity>,
        dailyMinutes: List<DailyCalendarMinutesEntity>,
    ) {
        deleteSegments()
        deleteDailyMinutes()
        deleteGroupMembers()
        deleteGroups()
        deleteCalendars()
        deleteAccounts()

        insertAccounts(accounts)
        insertCalendars(calendars)
        groups.forEach { (group, calendarIds) ->
            val groupId = insertGroup(group)
            insertGroupMembers(calendarIds.map { CalendarGroupMemberEntity(groupId, it) })
        }
        insertSegments(segments)
        insertDailyMinutes(dailyMinutes)
    }
}
