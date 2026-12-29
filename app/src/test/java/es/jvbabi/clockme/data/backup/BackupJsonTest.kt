package es.jvbabi.clockme.data.backup

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayOutputStream
import kotlin.time.Instant

class BackupJsonTest {

    private val backup = Backup(
        createdAt = Instant.parse("2026-12-29T10:00:00Z"),
        calendars = listOf(BackupCalendar(1, "com.google/jane", "jane", "Üni \"A\"", -1, active = true)),
        groups = listOf(BackupGroup("Study", null, setOf(1)), BackupGroup("Empty", -5)),
        events = listOf(
            BackupEvent(
                1, 9, LocalDate(2024, 2, 29),
                Instant.parse("2024-02-29T08:00:00.123Z"), Instant.parse("2024-02-29T09:00:00Z"), "Lecture",
            ),
        ),
    )

    private fun read(text: String) = BackupJson.read(text.byteInputStream())

    private fun write(backup: Backup) =
        ByteArrayOutputStream().also { BackupJson.write(backup, it) }.toString("UTF-8")

    @Test
    fun readsWhatItWrote() = assertEquals(backup, read(write(backup)))

    @Test
    fun readsTheFormatOfVersion1() {
        val text = """
            {"format":"circles-backup","version":1,"addedLater":true,"createdAt":"2026-12-29T10:00:00Z",
            "calendars":[{"id":1,"accountId":"com.google/jane","accountName":"jane","name":"Üni \"A\"","color":-1,"active":true}],
            "groups":[{"name":"Study","color":null,"calendarIds":[1]},{"name":"Empty","color":-5,"calendarIds":[]}],
            "events":[{"calendarId":1,"eventId":9,"date":"2024-02-29","start":"2024-02-29T08:00:00.123Z",
            "end":"2024-02-29T09:00:00Z","title":"Lecture"}]}
        """
        assertEquals(backup, read(text))
    }

    @Test
    fun rejectsOtherAndDamagedFiles() {
        val valid = write(backup)
        listOf("", "%PDF-1.7", "[]", "{}", valid.dropLast(20), valid.replace("2024-02-29\"", "nonsense\"")).forEach {
            assertThrows(it, BackupFormatException.Invalid::class.java) { read(it) }
        }
    }

    @Test
    fun rejectsNewerVersions() {
        assertThrows(BackupFormatException.TooNew::class.java) { read("""{"format":"circles-backup","version":2}""") }
    }
}
