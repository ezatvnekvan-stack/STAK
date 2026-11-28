package app.stak.nativeapp.data
import org.junit.Assert.*
import org.junit.Test
import app.stak.nativeapp.data.acquisition.resolutionStamp
import app.stak.nativeapp.data.acquisition.SourceSpecs
import app.stak.nativeapp.data.acquisition.sourceSpecs
class SourceSpecsTest {
    @Test fun amazonReleaseReadsEverySpec(){
        val s=sourceSpecs(SourceRelease("Carrie S01 2160p AMZN WEB-DL DDP5.1 Atmos DV HDR H265-FLUX",resolution="2160p",webdl=true,hdr=true,dolbyVision=true,atmos=true))
        assertEquals("4K",s.resolutionLabel);assertEquals("2160p",s.resolution)
        assertEquals("H.265",s.codec);assertEquals("DDP 5.1",s.audio)
        assertEquals("Dolby Vision · HDR",s.hdr);assertEquals("WEB-DL",s.source)
        assertTrue(s.dolbyVision);assertTrue(s.atmos)
    }
    @Test fun dottedNameWithHdr10Plus(){
        val s=sourceSpecs(SourceRelease("Carrie.2026.S01.2160p.AMZN.WEB-DL.DV.HDR10+.DDP5.1.Atmos.H265.MP4-BTM",resolution="2160p",webdl=true,hdr=true,dolbyVision=true,atmos=true))
        assertEquals("H.265",s.codec);assertEquals("DDP 5.1",s.audio)
        assertEquals("Dolby Vision · HDR10+",s.hdr);assertEquals("WEB-DL",s.source)
    }
    @Test fun av1WebRipWithoutAudioStaysHonest(){
        val s=sourceSpecs(SourceRelease("Keppi / Carrie [S01] (2026) WEB-DLRip-AV1 2160p | SDR | D P L",resolution="2160p"))
        assertEquals("AV1",s.codec);assertNull(s.audio);assertEquals("SDR",s.hdr);assertEquals("WEB-DL",s.source)
        assertFalse(s.dolbyVision)
    }
    @Test fun losslessAudioAndRemux(){
        val s=sourceSpecs(SourceRelease("Movie.2024.2160p.BluRay.REMUX.TrueHD.7.1.Atmos.H265",resolution="2160p",remux=true,hdr=false))
        assertEquals("TrueHD 7.1",s.audio);assertEquals("REMUX",s.source);assertEquals("H.265",s.codec)
        assertTrue(s.atmos);assertNull(s.hdr);assertEquals("BluRay",sourceSpecs(SourceRelease("Movie 1080p BluRay x264 AC3",webdl=false)).source)
    }
    @Test fun dtsVariantsAreNamed(){
        assertEquals("DTS-HD MA 5.1",sourceSpecs(SourceRelease("Film 1080p DTS-HD MA 5.1 x264")).audio)
        assertEquals("DTS:X",sourceSpecs(SourceRelease("Film 2160p DTS-X HEVC")).audio)
        assertEquals("DTS 5.1",sourceSpecs(SourceRelease("Film 1080p DTS 5.1 x264")).audio)
    }
    @Test fun unknownNameInventsNothing(){
        val s=sourceSpecs(SourceRelease("Fixture"))
        assertEquals("1080P",s.resolutionLabel);assertNull(s.codec);assertNull(s.audio);assertNull(s.hdr);assertNull(s.source)
        assertFalse(s.dolbyVision);assertFalse(s.atmos)
    }
    @Test fun flagsWinWhenTheNameIsQuiet(){
        val s=sourceSpecs(SourceRelease("Night.Signal.S01.2160p",resolution="2160p",hdr=true,dolbyVision=true,atmos=true,remux=true))
        assertEquals("Dolby Vision · HDR",s.hdr);assertEquals("REMUX",s.source);assertTrue(s.atmos)
    }
    @Test fun stampFollowsResolution(){
        assertEquals("4K",resolutionStamp("2160p"));assertEquals("1080P",resolutionStamp("1080p"));assertEquals("720P",resolutionStamp("720p"))
    }
}
