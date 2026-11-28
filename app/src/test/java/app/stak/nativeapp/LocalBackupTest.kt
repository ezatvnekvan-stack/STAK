package app.stak.nativeapp

import app.stak.nativeapp.data.*
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test
import app.stak.nativeapp.data.cloud.CloudBackupCodec
import app.stak.nativeapp.data.cloud.LocalBackup
import app.stak.nativeapp.data.cloud.LocalBackupException
import app.stak.nativeapp.data.net.text

class LocalBackupTest {
    private fun snapshot()=JsonParser.parseString("""
        {"format":1,"schema":4,
         "settings":{"accent_color":{"type":"long","value":16717601},"reduced_motion":{"type":"boolean","value":false}},
         "secrets":{"torbox_key":"synthetic-token","jellyfin_token":"synthetic-jellyfin"},
         "watchlist":[{"imdbId":"tt1234567","type":"movie","name":"Synthetic Title","progress":0.25}],
         "tracking":[{"id":"tt1234567","type":"movie","name":"Synthetic Title","played":false,"progress":0.25,"scope":"local"}],
         "documents":[{"key":"home_rows","value":"[]"}]}
    """).asJsonObject

    @Test fun encryptedFileRoundTripsWithoutPlaintext(){
        val text=LocalBackup.encode(snapshot(),"backup-password".toCharArray())
        assertFalse(text.contains("synthetic-token"))
        assertFalse(text.contains("Synthetic Title"))
        val restored=LocalBackup.decode(text,"backup-password".toCharArray())
        assertEquals(setOf("torbox_key","jellyfin_token"),restored.secrets.keys)
        assertEquals("synthetic-token",restored.secrets["torbox_key"])
        assertEquals(16717601L,restored.json.getAsJsonObject("settings").getAsJsonObject("accent_color").get("value").asLong)
        assertEquals(1,restored.watchlist.size);assertEquals("tt1234567",restored.watchlist.single().imdbId)
        assertEquals(1,restored.tracking.size);assertEquals("local",restored.tracking.single().scope)
        assertEquals(1,restored.documents.size)
    }

    @Test fun theSamePasswordAndDataProduceADifferentEnvelopeEachTime(){
        val one=LocalBackup.encode(snapshot(),"backup-password".toCharArray())
        val two=LocalBackup.encode(snapshot(),"backup-password".toCharArray())
        assertNotEquals(one,two)
        assertEquals(LocalBackup.decode(one,"backup-password".toCharArray()).fingerprint,LocalBackup.decode(two,"backup-password".toCharArray()).fingerprint)
    }

    @Test fun wrongPasswordIsRejectedWithAReadableMessage(){
        val text=LocalBackup.encode(snapshot(),"backup-password".toCharArray())
        val error=runCatching{LocalBackup.decode(text,"another-password".toCharArray())}.exceptionOrNull()
        assertTrue(error is LocalBackupException)
        assertTrue(error?.message.orEmpty().contains("Wrong password"))
    }

    @Test fun modifiedCiphertextIsRejected(){
        val text=LocalBackup.encode(snapshot(),"backup-password".toCharArray())
        val envelope=JsonParser.parseString(text).asJsonObject
        val bytes=java.util.Base64.getDecoder().decode(envelope["data"].asString);bytes[0]=(bytes[0].toInt()xor 1).toByte()
        envelope.addProperty("data",java.util.Base64.getEncoder().encodeToString(bytes))
        assertTrue(runCatching{LocalBackup.decode(envelope.toString(),"backup-password".toCharArray())}.exceptionOrNull() is LocalBackupException)
    }

    @Test fun shortPasswordsAreRejected(){
        assertTrue(runCatching{LocalBackup.encode(snapshot(),"short".toCharArray())}.isFailure)
    }

    @Test fun nonBackupFilesAreRejected(){
        listOf("", "{}", "not json", """{"format":1}""").forEach{text->
            assertTrue(runCatching{LocalBackup.decode(text,"backup-password".toCharArray())}.exceptionOrNull() is LocalBackupException)
        }
    }

    @Test fun aCloudEnvelopeCannotBeOpenedAsALocalFile(){
        val user="00000000-0000-4000-8000-000000000001"
        val key=CloudBackupCodec.key("backup-password".toCharArray(),user)
        val envelope=CloudBackupCodec.seal(snapshot(),key,user)
        assertTrue(runCatching{LocalBackup.decode(envelope.toString(),"backup-password".toCharArray())}.exceptionOrNull() is LocalBackupException)
    }

    @Test fun aLocalFileCannotBeOpenedAsACloudEnvelope(){
        val user="00000000-0000-4000-8000-000000000001"
        val envelope=JsonParser.parseString(LocalBackup.encode(snapshot(),"backup-password".toCharArray())).asJsonObject
        val key=CloudBackupCodec.key("backup-password".toCharArray(),user)
        assertTrue(runCatching{CloudBackupCodec.open(envelope,key,user)}.isFailure)
    }

    @Test fun anUnsupportedSnapshotSchemaIsRejectedBeforeRestoring(){
        val key=CloudBackupCodec.localKey("backup-password".toCharArray())
        val text=CloudBackupCodec.sealLocal(snapshot().apply{addProperty("schema",3)},key).toString()
        val error=runCatching{LocalBackup.decode(text,"backup-password".toCharArray())}.exceptionOrNull()
        assertTrue(error is LocalBackupException)
        assertTrue(error?.message.orEmpty().contains("cannot be restored"))
    }

    @Test fun localKeyDerivationIsStableAndPasswordScoped(){
        val one=CloudBackupCodec.localKey("backup-password".toCharArray())
        assertArrayEquals(one,CloudBackupCodec.localKey("backup-password".toCharArray()))
        assertFalse(one.contentEquals(CloudBackupCodec.localKey("other-password".toCharArray())))
        val cloud=CloudBackupCodec.key("backup-password".toCharArray(),"00000000-0000-4000-8000-000000000001")
        assertFalse(one.contentEquals(cloud))
    }
}
