package app.stak.nativeapp.data.catalog

import java.text.Normalizer

/**
 * Name-based release facts: resolution, source, HDR, audio and release group.
 *
 * This is the first layer of the ranking work: it is pure, cheap (a handful of precompiled regex per
 * name) and shared by the source probe, Find Sources and the future TRaSH scoring. It never invents a
 * fact: what the name does not say stays null.
 */
data class ReleaseFacts(
    val resolution: Int? = null,
    val remux: Boolean = false,
    val webDl: Boolean = false,
    val webRip: Boolean = false,
    val bluRay: Boolean = false,
    val hdr: Boolean = false,
    val dolbyVision: Boolean = false,
    val atmos: Boolean = false,
    val group: String? = null,
    val rejected: Boolean = false
)

private val CAM = Regex("(?i)(?<![a-z0-9])(cam|hdcam|hdts|ts|tc|telecine|telesync|screener|scr)(?![a-z0-9])")
private val THREE_D = Regex("(?i)(?<![a-z0-9])(3d|hsbs|half[ ._-]?sbs)(?![a-z0-9])")
private val RES_2160 = Regex("(?i)(?<![a-z0-9])(2160p|4k)(?![a-z0-9])")
private val RES_1080 = Regex("(?i)(?<![a-z0-9])1080p(?![a-z0-9])")
private val RES_720 = Regex("(?i)(?<![a-z0-9])720p(?![a-z0-9])")
private val REMUX = Regex("(?i)(?<![a-z0-9])remux(?![a-z0-9])")
private val WEB_DL = Regex("(?i)(?<![a-z0-9])web[ ._-]?dl(?![a-z0-9])")
private val WEB_RIP = Regex("(?i)(?<![a-z0-9])web[ ._-]?rip(?![a-z0-9])")
private val WEB_ANY = Regex("(?i)(?<![a-z0-9])web(?![a-z0-9])")
private val BRRIP = Regex("(?i)(?<![a-z0-9])(brrip|bdrip)(?![a-z0-9])")
private val BLURAY = Regex("(?i)(?<![a-z0-9])(blu[ ._-]?ray|bdrip|brrip|bdremux)(?![a-z0-9])")
private val HDR = Regex("(?i)(?<![a-z0-9])(hdr10\\+?|hdr|hlg)(?![a-z0-9])")
private val DV = Regex("(?i)(?<![a-z0-9])(dv|dovi|dolby[ ._-]?vision)(?![a-z0-9])")
private val ATMOS = Regex("(?i)(?<![a-z0-9])atmos(?![a-z0-9])")
private val SXXE = Regex("(?i)(^|[ ._-])s(\\d{1,2})[ ._-]?e(\\d{1,3})")
private val NXNN = Regex("(?i)(^|[ ._-])(\\d{1,2})x(\\d{2})([ ._-]|$)")
private val SXX = Regex("(?i)(^|[ ._-])s(\\d{1,2})([ ._-]|$)")
private val GROUP_SUFFIX = Regex("(?i)-([a-z0-9]{2,20})$")
/** Normalised title: lowercase, no diacritics, single spaces, no punctuation. */
fun normalizeTitle(raw: String): String {
    val folded = Normalizer.normalize(raw, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
    return folded.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()
}

fun releaseFacts(name: String): ReleaseFacts {
    fun has(regex: Regex) = regex.containsMatchIn(name)
    val resolution = when {
        has(RES_2160) -> 2160
        has(RES_1080) -> 1080
        has(RES_720) -> 720
        else -> null
    }
    val group = GROUP_SUFFIX.find(name.trim())?.groupValues?.get(1)?.lowercase()
        ?.takeIf { it !in setOf("x264", "x265", "h264", "h265", "av1", "hevc") }
    return ReleaseFacts(
        resolution = resolution,
        remux = has(REMUX),
        webDl = has(WEB_DL) || (has(WEB_ANY) && !has(WEB_RIP)),
        webRip = has(WEB_RIP),
        bluRay = has(BLURAY),
        hdr = has(HDR),
        dolbyVision = has(DV),
        atmos = has(ATMOS),
        group = group,
        rejected = has(CAM) || has(THREE_D)
    )
}

/** 1 = UHD remux, 2 = UHD web/bluray, 3 = 1080p remux/web-dl, 4 = everything else, 0 = unusable. */
fun releaseTier(name: String): Int {
    val facts = releaseFacts(name)
    if (facts.rejected) return 0
    val resolution = facts.resolution ?: return 4
    // A "2160p BRRip/BDRip" is an upscale of a smaller source, not a UHD release.
    if (resolution >= 2160 && BRRIP.containsMatchIn(name)) return 4
    return when {
        resolution >= 2160 && facts.remux -> 1
        resolution >= 2160 && (facts.webDl || facts.bluRay) -> 2
        resolution >= 1080 && (facts.remux || facts.webDl) -> 3
        else -> 4
    }
}

/** Parsed season/episode, for matching a provider result to the requested scope. */
fun releaseEpisode(name: String): Pair<Int, Int>? {
    SXXE.find(name)?.let { match ->
        return match.groupValues[2].toIntOrNull()?.let { season ->
            match.groupValues[3].toIntOrNull()?.let { episode -> season to episode }
        }
    }
    NXNN.find(name)?.let { match ->
        return match.groupValues[2].toIntOrNull()?.let { season ->
            match.groupValues[3].toIntOrNull()?.let { episode -> season to episode }
        }
    }
    return null
}

fun releaseSeasonOnly(name: String): Int? = releaseEpisode(name)?.first ?: SXX.find(name)?.groupValues?.get(2)?.toIntOrNull()

/**
 * TRaSH-style "good group" list, kept small and honest: these are groups TRaSH names as trusted for
 * their source. Unknown groups are not penalised here - the ranker scores them elsewhere.
 */
val TRUSTED_GROUPS: Set<String> = setOf(
    "fgt", "framestor", "bhdstudio", "pmp", "3l", "tayto", "playbd",
    "ntb", "flux", "playweb", "smurf", "kitsune", "cmrg", "cm", "evo", "unikn0wn"
)
