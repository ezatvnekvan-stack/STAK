package app.stak.nativeapp.data.cloud
import android.content.ContentResolver
import android.net.Uri
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.GeneralSecurityException
import app.stak.nativeapp.data.net.text

/** A restore problem that is safe to show to the user. */
class LocalBackupException(message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * Manual, password-protected export of the same logical snapshot the cloud account uses:
 * settings, credentials, watchlist, tracking and preference documents. The file never
 * contains device-bound material, so it restores on any device signed with any build key.
 */
object LocalBackup {
    const val MIME = "application/json"
    private const val MAX_FILE_BYTES = CloudBackupCodec.MAX_ENVELOPE.toLong() + 64L * 1024L

    /** Encrypted envelope text, ready to be written to a document. */
    fun encode(snapshot: JsonObject, password: CharArray): String {
        require(password.size >= 8) { "Use a backup password with at least 8 characters." }
        return CloudBackupCodec.sealLocal(snapshot, CloudBackupCodec.localKey(password)).toString()
    }

    /** Decrypts, authenticates and fully validates the file before anything is written. */
    fun decode(text: String, password: CharArray): CloudSnapshot {
        if (text.toByteArray(Charsets.UTF_8).size > MAX_FILE_BYTES) throw LocalBackupException("This file is too large to be a STAK backup.")
        val parsed = runCatching { JsonParser.parseString(text) }.getOrElse { throw LocalBackupException("This file is not a STAK backup.", it) }
        if (!parsed.isJsonObject) throw LocalBackupException("This file is not a STAK backup.")
        val envelope: JsonObject = parsed.asJsonObject
        if (envelope.get("scope")?.takeIf { it.isJsonPrimitive }?.asString != "local") throw LocalBackupException("This file is not a STAK backup.")
        val key = CloudBackupCodec.localKey(password)
        val json = try {
            CloudBackupCodec.openLocal(envelope, key)
        } catch (error: GeneralSecurityException) {
            throw LocalBackupException("Wrong password, or the backup file is damaged.", error)
        } catch (error: RuntimeException) {
            throw LocalBackupException("Wrong password, or the backup file is damaged.", error)
        }
        return try {
            validateCloudSnapshot(json)
        } catch (error: RuntimeException) {
            throw LocalBackupException("This backup cannot be restored: ${error.message ?: "unsupported data"}.", error)
        }
    }

    suspend fun write(resolver: ContentResolver, uri: Uri, snapshot: JsonObject, password: CharArray) = withContext(Dispatchers.IO) {
        val text = encode(snapshot, password)
        val stream = resolver.openOutputStream(uri, "wt") ?: throw LocalBackupException("The chosen file could not be written.")
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)); it.flush() }
    }

    suspend fun read(resolver: ContentResolver, uri: Uri): String = withContext(Dispatchers.IO) {
        val input = resolver.openInputStream(uri) ?: throw LocalBackupException("The chosen file could not be read.")
        input.use { stream ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(32 * 1024)
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                if (out.size() + count > MAX_FILE_BYTES) throw LocalBackupException("This file is too large to be a STAK backup.")
                out.write(buffer, 0, count)
            }
            out.toString(Charsets.UTF_8.name())
        }
    }
}
