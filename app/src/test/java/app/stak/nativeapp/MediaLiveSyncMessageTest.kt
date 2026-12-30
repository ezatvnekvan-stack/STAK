package app.stak.nativeapp

import app.stak.nativeapp.data.library.syncMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaLiveSyncMessageTest {
    @Test fun playbackMessagesBecomePlaybackSignals() {
        listOf("PlaybackStart", "PlaybackProgress", "PlaybackStopped").forEach { type ->
            val signal = syncMessage("""{"MessageType":"$type","Data":{}}""", "user-1")
            assertEquals(setOf("playback"), signal?.reasons)
        }
    }

    @Test fun sessionMessagesStaySessionSignals() {
        listOf("Sessions", "Playstate", "SessionEnded").forEach { type ->
            val signal = syncMessage("""{"MessageType":"$type","Data":{}}""", "user-1")
            assertEquals(setOf("session"), signal?.reasons)
        }
    }

    @Test fun userDataChangedStillMapsToUserDataForTheSameUser() {
        val signal = syncMessage("""{"MessageType":"UserDataChanged","Data":{"UserId":"user-1","UserDataList":[{"ItemId":"abc"}]}}""", "user-1")
        assertEquals(setOf("userdata"), signal?.reasons)
        assertEquals(setOf("abc"), signal?.ids)
        assertNull(syncMessage("""{"MessageType":"UserDataChanged","Data":{"UserId":"other","UserDataList":[]}}""", "user-1"))
    }
}
