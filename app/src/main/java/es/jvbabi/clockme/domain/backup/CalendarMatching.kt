package es.jvbabi.clockme.domain.backup

import es.jvbabi.clockme.data.backup.BackupCalendar
import es.jvbabi.clockme.data.calendar.Calendar
import es.jvbabi.clockme.data.calendar.CalendarAccount

/** A calendar on this device with the account it belongs to. */
data class DeviceCalendar(val account: CalendarAccount, val calendar: Calendar)

/**
 * Finds the calendars of a backup on this device, by their id in the backup. Calendar ids differ
 * between devices, so they are recognized by, in this order:
 * 1. account, name and id (the same device, also with several calendars of one name)
 * 2. account and name
 * 3. name only, as the account may be set up under another name or by another app
 *
 * Only unambiguous matches count, so no history ends up in the wrong calendar. Calendars that are
 * not on the device are missing in the result.
 */
fun matchCalendars(
    backupCalendars: List<BackupCalendar>,
    deviceAccounts: List<CalendarAccount>,
): Map<Long, DeviceCalendar> {
    val matches = mutableMapOf<Long, DeviceCalendar>()
    val openBackup = backupCalendars.toMutableList()
    val openDevice = deviceAccounts
        .flatMap { account -> account.calendars.map { DeviceCalendar(account, it) } }
        .toMutableList()

    fun <K> matchBy(backupKey: (BackupCalendar) -> K, deviceKey: (DeviceCalendar) -> K) {
        val device = openDevice.groupBy(deviceKey)
        openBackup.groupBy(backupKey).forEach { (key, calendars) ->
            val calendar = calendars.singleOrNull() ?: return@forEach
            val match = device[key]?.singleOrNull() ?: return@forEach
            matches[calendar.id] = match
            openBackup -= calendar
            openDevice -= match
        }
    }

    matchBy({ Triple(it.accountId, it.name, it.id) }, { Triple(it.account.id, it.calendar.name, it.calendar.id) })
    matchBy({ it.accountId to it.name }, { it.account.id to it.calendar.name })
    matchBy({ it.name }, { it.calendar.name })
    return matches
}
