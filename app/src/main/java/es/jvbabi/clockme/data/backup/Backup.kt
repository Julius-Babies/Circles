package es.jvbabi.clockme.data.backup

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/**
 * Everything the user has in the app, as it is written to a backup file (see [BackupJson]).
 *
 * The ids in here are those of the device the backup was made on and only link the parts of the
 * backup with each other: the system hands out new calendar ids on every device.
 *
 * Left out is what follows from the rest or only concerns the device: the minutes per day (summed
 * up from the [events]) and when the events were last synced.
 */
@Serializable
data class Backup(
    val createdAt: Instant,
    /** The active calendars, and inactive ones that are in a group. */
    val calendars: List<BackupCalendar>,
    val groups: List<BackupGroup>,
    val events: List<BackupEvent>,
)

@Serializable
data class BackupCalendar(
    val id: Long,
    val accountId: String,
    val accountName: String,
    val name: String,
    val color: Int,
    val active: Boolean,
)

@Serializable
data class BackupGroup(
    val name: String,
    val color: Int? = null,
    val calendarIds: Set<Long> = emptySet(),
)

/** The part of an event that lies on one [date]. */
@Serializable
data class BackupEvent(
    val calendarId: Long,
    val eventId: Long,
    val date: LocalDate,
    val start: Instant,
    val end: Instant,
    val title: String = "",
)
