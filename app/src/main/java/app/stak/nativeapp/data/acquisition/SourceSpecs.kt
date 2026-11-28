package app.stak.nativeapp.data.acquisition
import java.util.Locale
import app.stak.nativeapp.data.SourceRelease

/**
 * Presentation-only reading of a release name for the Find sources spec sheet.
 * Nothing is invented: a part the name does not carry stays null and the card
 * shows a dash instead of a guess.
 */
data class SourceSpecs(
    /** The short stamp for the rail: `4K`, `1080P`. */
    val resolutionLabel: String,
    /** The technical resolution value: `2160p`. */
    val resolution: String?,
    val codec: String?,
    val audio: String?,
    val hdr: String?,
    val dolbyVision: Boolean,
    val atmos: Boolean,
    val source: String?
)

private val RESOLUTION_TOKEN = Regex("\\b(2160|1080|720|576|480)P\\b")
private val CODEC_HEVC = Regex("\\bHEVC\\b|\\bH[. ]?265\\b|\\bX265\\b")
private val CODEC_AVC = Regex("\\bAVC\\b|\\bH[. ]?264\\b|\\bX264\\b")
private val CODEC_AV1 = Regex("\\bAV1\\b")
private val CODEC_VP9 = Regex("\\bVP9\\b")
private val CODEC_XVID = Regex("\\bXVID\\b")
private val CHANNELS = Regex("(?<![0-9])([257])[.]([01])(?![0-9])")
private val AUDIO_TRUEHD = Regex("(?<![A-Z0-9])TRUE[- .]?HD(?![A-Z])")
private val AUDIO_DTS_HD = Regex("(?<![A-Z0-9])DTS[- .]?HD(?:[- .]?MA)?(?![A-Z])")
private val AUDIO_DTS_X = Regex("(?<![A-Z0-9])DTS[- .]?X(?![A-Z])")
private val AUDIO_DTS = Regex("(?<![A-Z0-9])DTS(?![A-Z])")
private val AUDIO_DDP = Regex("(?<![A-Z0-9])DD(?:P)?(?:\\+|PLUS)?(?![A-Z])")
private val AUDIO_EAC3 = Regex("(?<![A-Z0-9])E[- .]?AC[- .]?3(?![0-9])")
private val AUDIO_AC3 = Regex("(?<![A-Z0-9])AC[- .]?3(?![0-9])")
private val AUDIO_AAC = Regex("(?<![A-Z0-9])AAC(?![A-Z])")
private val AUDIO_FLAC = Regex("(?<![A-Z0-9])FLAC(?![A-Z])")
private val AUDIO_OPUS = Regex("(?<![A-Z0-9])OPUS(?![A-Z])")
private val HDR10_PLUS = Regex("HDR10\\+|HDR10P(?:LUS)?")
private val HDR10_EXPLICIT = Regex("HDR10(?![+P])")
private val HDR_ANY = Regex("HDR")
private val SDR = Regex("\\bSDR\\b")
private val DOLBY_VISION = Regex("\\bDOLBY[. ]?VISION\\b|\\bDV\\b")
private val SOURCE_WEBRIP = Regex("\\bWEB[- .]?RIP\\b")
private val SOURCE_WEBDL = Regex("\\bWEB[- .]?DL\\b|\\bWEB\\b")
private val SOURCE_BLURAY = Regex("\\bBLU[- .]?RAY\\b|\\bBD[- .]?RIP\\b|\\bBR[- .]?RIP\\b")
private val SOURCE_REMUX = Regex("\\bREMUX\\b")
private val SOURCE_HDTV = Regex("\\bHDTV\\b")

/** Resolution stamp used by the filter marks and the card rail. */
fun resolutionStamp(resolution: String?): String = when (resolution?.lowercase(Locale.US)) {
    "2160p", "4k" -> "4K"
    "1080p" -> "1080P"
    "720p" -> "720P"
    "480p" -> "480P"
    null -> "—"
    else -> resolution.uppercase(Locale.US)
}

fun sourceSpecs(release: SourceRelease): SourceSpecs {
    val name = release.name.uppercase(Locale.US)
    val resolution = release.resolution.takeIf { it.isNotBlank() }
        ?: RESOLUTION_TOKEN.find(name)?.let { "${it.groupValues[1]}p" }
    val codec = when {
        CODEC_HEVC.containsMatchIn(name) -> "H.265"
        CODEC_AVC.containsMatchIn(name) -> "H.264"
        CODEC_AV1.containsMatchIn(name) -> "AV1"
        CODEC_VP9.containsMatchIn(name) -> "VP9"
        CODEC_XVID.containsMatchIn(name) -> "XviD"
        else -> null
    }
    val channels = CHANNELS.find(name)?.let { "${it.groupValues[1]}.${it.groupValues[2]}" }
    val audioCodec = when {
        AUDIO_TRUEHD.containsMatchIn(name) -> "TrueHD"
        AUDIO_DTS_HD.containsMatchIn(name) -> if (name.contains("DTS-HD MA") || name.contains("DTS HD MA")) "DTS-HD MA" else "DTS-HD"
        AUDIO_DTS_X.containsMatchIn(name) -> "DTS:X"
        AUDIO_DTS.containsMatchIn(name) -> "DTS"
        AUDIO_DDP.containsMatchIn(name) -> "DDP"
        AUDIO_EAC3.containsMatchIn(name) -> "E-AC3"
        AUDIO_AC3.containsMatchIn(name) -> "AC3"
        AUDIO_AAC.containsMatchIn(name) -> "AAC"
        AUDIO_FLAC.containsMatchIn(name) -> "FLAC"
        AUDIO_OPUS.containsMatchIn(name) -> "Opus"
        else -> null
    }
    val audio = audioCodec?.let { codecName -> channels?.let { "$codecName $it" } ?: codecName }
    val dolbyVision = release.dolbyVision || DOLBY_VISION.containsMatchIn(name)
    val hdr10Plus = HDR10_PLUS.containsMatchIn(name)
    val hdr10 = HDR10_EXPLICIT.containsMatchIn(name)
    val hdrAny = release.hdr || HDR_ANY.containsMatchIn(name)
    val atmos = release.atmos || name.contains("ATMOS")
    val hdr = when {
        dolbyVision && hdr10Plus -> "Dolby Vision · HDR10+"
        dolbyVision && hdr10 -> "Dolby Vision · HDR10"
        dolbyVision && hdrAny -> "Dolby Vision · HDR"
        dolbyVision -> "Dolby Vision"
        hdr10Plus -> "HDR10+"
        hdr10 -> "HDR10"
        hdrAny -> "HDR"
        SDR.containsMatchIn(name) -> "SDR"
        else -> null
    }
    val source = when {
        release.remux || SOURCE_REMUX.containsMatchIn(name) -> "REMUX"
        release.webdl -> "WEB-DL"
        SOURCE_WEBRIP.containsMatchIn(name) -> "WEBRip"
        SOURCE_WEBDL.containsMatchIn(name) -> "WEB-DL"
        SOURCE_BLURAY.containsMatchIn(name) -> "BluRay"
        SOURCE_HDTV.containsMatchIn(name) -> "HDTV"
        else -> null
    }
    return SourceSpecs(
        resolutionLabel = resolutionStamp(resolution),
        resolution = resolution,
        codec = codec,
        audio = audio,
        hdr = hdr,
        dolbyVision = dolbyVision,
        atmos = atmos,
        source = source
    )
}
