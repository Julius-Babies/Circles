package es.jvbabi.clockme.data.backup

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import java.io.InputStream
import java.io.OutputStream

sealed class BackupFormatException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    /** Not a backup of this app, or a damaged one. */
    class Invalid(cause: Throwable? = null) : BackupFormatException("Not a valid backup", cause)

    /** Written by a newer version of the app, in a format this one doesn't know. */
    class TooNew(version: Int) : BackupFormatException("Unknown backup version $version")
}

/** Reads and writes a [Backup] as JSON, marked with the format's name and version. */
@OptIn(ExperimentalSerializationApi::class)
object BackupJson {

    private const val FORMAT = "circles-backup"
    private const val KEY_FORMAT = "format"
    private const val KEY_VERSION = "version"

    /** Increase on a change older app versions can't read; added optional fields don't need it. */
    const val VERSION = 1

    private val json = Json { ignoreUnknownKeys = true }

    fun write(backup: Backup, output: OutputStream) {
        val header = mapOf(KEY_FORMAT to JsonPrimitive(FORMAT), KEY_VERSION to JsonPrimitive(VERSION))
        val content = json.encodeToJsonElement(Backup.serializer(), backup).jsonObject
        json.encodeToStream(JsonObject.serializer(), JsonObject(header + content), output)
    }

    /** @throws BackupFormatException if [input] is no backup this version can read */
    fun read(input: InputStream): Backup {
        try {
            val content = json.decodeFromStream(JsonObject.serializer(), input)
            if ((content[KEY_FORMAT] as? JsonPrimitive)?.content != FORMAT) throw BackupFormatException.Invalid()
            val version = (content[KEY_VERSION] as? JsonPrimitive)?.intOrNull ?: throw BackupFormatException.Invalid()
            if (version > VERSION) throw BackupFormatException.TooNew(version)
            return json.decodeFromJsonElement(Backup.serializer(), content)
        } catch (e: SerializationException) {
            throw BackupFormatException.Invalid(e)
        } catch (e: IllegalArgumentException) {
            throw BackupFormatException.Invalid(e)
        }
    }
}
