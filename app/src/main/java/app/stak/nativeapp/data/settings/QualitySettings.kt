package app.stak.nativeapp.data.settings
import com.google.gson.Gson
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.rules.WatchModes
import app.stak.nativeapp.data.rules.watchRuleIdFor
import app.stak.nativeapp.data.rules.WatchRuleModel
import app.stak.nativeapp.data.rules.WatchRules

/**
 * The whole quality contract of one Auto-add rule in one value object, so the
 * series and movie editors can share the same controls and the same sentence.
 */
data class QualityChoice(
    val resolution: String = WatchModes.RESOLUTION_2160_PREFERRED,
    val waitHours: Int = 72,
    val releases: Set<String> = setOf(WatchModes.RELEASE_WEBDL, WatchModes.RELEASE_BLURAY, WatchModes.RELEASE_REMUX),
    val hdr: String = WatchModes.MODE_PREFERRED,
    val dv: String = WatchModes.MODE_PREFERRED,
    val atmos: String = WatchModes.MODE_PREFERRED,
    val language: String = WatchModes.LANG_ANY,
    val maxGb: Double? = null,
    val checkMinutes: Int = WatchModes.DEFAULT_CHECK_MINUTES,
    val preferDynamicRange: Boolean = false,
    // Scope (series only)
    val allSeasons: Boolean = true,
    val seasons: Set<Int> = emptySet(),
    val includeSpecials: Boolean = false,
    val onlyNew: Boolean = false
) {
    companion object {
        fun fromRule(rule: WatchRuleModel) = QualityChoice(
            resolution = rule.resolutionMode,
            waitHours = rule.resolutionWaitHours,
            releases = rule.releaseTypes.toSet(),
            hdr = rule.hdrMode, dv = rule.dvMode, atmos = rule.atmosMode,
            language = rule.languageMode,
            maxGb = rule.maxEpisodeGb,
            checkMinutes = rule.checkMinutes,
            preferDynamicRange = rule.preferDynamicRange,
            allSeasons = rule.watchedSeasons.isEmpty(),
            seasons = rule.watchedSeasons.toSet(),
            includeSpecials = rule.includeSpecials,
            onlyNew = rule.onlyNewEpisodes
        )
    }
}

data class QualityPreset(val name: String, val subtitle: String, val choice: QualityChoice)

object QualityPresets {
    val all = listOf(
        QualityPreset("4K first", "4K, DV/HDR preferred, 1080p after 3 days", QualityChoice()),
        QualityPreset("HDR/DV first", "DV/HDR beats resolution, 1080p allowed", QualityChoice(preferDynamicRange = true, waitHours = 168)),
        QualityPreset("Balanced", "4K if cached, otherwise 1080p now", QualityChoice(waitHours = 0)),
        QualityPreset("Small files", "1080p WEB-DL, max 8 GB", QualityChoice(
            resolution = WatchModes.RESOLUTION_1080_ONLY, waitHours = 0,
            releases = setOf(WatchModes.RELEASE_WEBDL), maxGb = 8.0))
    )

    private fun key(c: QualityChoice) = listOf(
        c.resolution, c.waitHours.toString(), c.releases.sorted().joinToString(","),
        c.hdr, c.dv, c.atmos, c.language, c.maxGb?.toString() ?: "-", c.checkMinutes.toString(),
        c.preferDynamicRange.toString()
    ).joinToString("|")

    internal fun sameQuality(a: QualityChoice, b: QualityChoice) = key(a) == key(b)

    fun nameFor(choice: QualityChoice): String =
        all.firstOrNull { sameQuality(it.choice, choice) }?.name ?: QualityProfileDocument.CUSTOM

    /** The preset to apply, preserving the scope fields of the current choice. */
    fun apply(name: String, current: QualityChoice): QualityChoice =
        all.firstOrNull { it.name == name }?.choice?.copy(
            allSeasons = current.allSeasons, seasons = current.seasons,
            includeSpecials = current.includeSpecials, onlyNew = current.onlyNew
        ) ?: current
}

data class SavedProfile(val name: String, val choice: QualityChoice)

internal val FIRST_QUALITY_PRESET: String get() = QualityPresets.all.first().name

/**
 * The persisted quality profiles, kept pure so the rules are testable without
 * Android's preferences. Built-in presets stay code-defined; the user's own
 * profiles are named copies, and each kind remembers which profile a new
 * follow starts from.
 *
 * A follow copies the chosen profile into the rule, so editing or deleting a
 * profile never changes a title that already follows it.
 */
data class QualityProfileDocument(
    val profiles: List<SavedProfile> = emptyList(),
    val defaultSeries: String = FIRST_QUALITY_PRESET,
    val defaultMovie: String = FIRST_QUALITY_PRESET
) {
    companion object {
        const val MAX_SAVED = 12
        const val MAX_NAME = 40
        const val CUSTOM = "Custom"

        fun isPresetName(name: String): Boolean = QualityPresets.all.any { it.name == name }
    }

    /** Saved profiles, newest last, without blanks or duplicates. */
    fun saved(): List<SavedProfile> = profiles
        .filter { it.name.isNotBlank() }
        .distinctBy { it.name }
        .takeLast(MAX_SAVED)

    fun savedNamed(name: String): SavedProfile? = saved().lastOrNull { it.name == name }

    fun resolve(name: String): QualityChoice? =
        QualityPresets.all.firstOrNull { it.name == name }?.choice ?: savedNamed(name)?.choice

    fun names(): List<String> = (QualityPresets.all.map { it.name } + saved().map { it.name }).distinct()

    fun defaultName(kind: String): String = if (kind == "movie") defaultMovie else defaultSeries

    fun choiceFor(kind: String): QualityChoice =
        resolve(defaultName(kind)) ?: QualityPresets.all.first().choice

    /** The profile's quality fields, keeping this title's own scope (seasons etc.). */
    fun appliedTo(name: String, current: QualityChoice): QualityChoice {
        val chosen = resolve(name) ?: return current
        return chosen.copy(
            allSeasons = current.allSeasons, seasons = current.seasons,
            includeSpecials = current.includeSpecials, onlyNew = current.onlyNew
        )
    }

    /** Which profile (preset or saved) matches these quality settings, or "Custom". */
    fun nameFor(choice: QualityChoice): String {
        QualityPresets.all.firstOrNull { QualityPresets.sameQuality(it.choice, choice) }?.let { return it.name }
        saved().lastOrNull { QualityPresets.sameQuality(it.choice, choice) }?.let { return it.name }
        return CUSTOM
    }

    fun withSaved(name: String, choice: QualityChoice): QualityProfileDocument {
        val clean = name.trim()
        if (clean.isBlank() || clean.length > MAX_NAME || isPresetName(clean)) return this
        val others = saved().filterNot { it.name == clean }
        if (savedNamed(clean) == null && others.size >= MAX_SAVED) return this
        return copy(profiles = others + SavedProfile(clean, choice))
    }

    fun renamed(from: String, to: String): QualityProfileDocument {
        val clean = to.trim()
        val existing = savedNamed(from) ?: return this
        if (clean == from || clean.isBlank() || clean.length > MAX_NAME || isPresetName(clean) || savedNamed(clean) != null) return this
        return copy(
            profiles = saved().map { if (it.name == from) SavedProfile(clean, existing.choice) else it },
            defaultSeries = if (defaultSeries == from) clean else defaultSeries,
            defaultMovie = if (defaultMovie == from) clean else defaultMovie
        )
    }

    fun deleted(name: String): QualityProfileDocument = copy(
        profiles = saved().filterNot { it.name == name },
        defaultSeries = if (defaultSeries == name) FIRST_QUALITY_PRESET else defaultSeries,
        defaultMovie = if (defaultMovie == name) FIRST_QUALITY_PRESET else defaultMovie
    )

    fun withDefault(name: String, kind: String): QualityProfileDocument =
        if (resolve(name) == null) this
        else if (kind == "movie") copy(defaultMovie = name) else copy(defaultSeries = name)

    fun isDefault(name: String, kind: String): Boolean = defaultName(kind) == name

    /** Null when the name can be used, otherwise the reason to show. */
    fun checkName(name: String, renaming: String? = null): String? {
        val clean = name.trim()
        if (clean.isEmpty()) return "Enter a profile name."
        if (clean.length > MAX_NAME) return "Use at most $MAX_NAME characters."
        if (isPresetName(clean)) return "\"$clean\" is a built-in preset; choose another name."
        if (savedNamed(clean) != null && clean != renaming) return "A profile with this name already exists."
        val renamingSaved = renaming != null && savedNamed(renaming) != null
        if (!renamingSaved && saved().size >= MAX_SAVED) return "At most $MAX_SAVED profiles. Delete one first."
        return null
    }

    /** A free name for "Duplicate". */
    fun copyNameOf(name: String): String {
        val base = "$name copy"
        if (savedNamed(base) == null && !isPresetName(base)) return base
        var index = 2
        while (savedNamed("$base $index") != null || isPresetName("$base $index")) index++
        return "$base $index"
    }
}

/** JSON shape of [QualityProfileDocument]; missing fields never break the app. */
object QualityProfileCodec {
    private data class Stored(
        val profiles: List<SavedProfile?>? = null,
        val defaultSeries: String? = null,
        val defaultMovie: String? = null
    )

    fun decode(json: String?): QualityProfileDocument {
        if (json.isNullOrBlank()) return QualityProfileDocument()
        val stored = runCatching { Gson().fromJson(json, Stored::class.java) }.getOrNull()
            ?: return QualityProfileDocument()
        val profiles = stored.profiles.orEmpty().mapNotNull { item ->
            val name = item?.name?.trim().orEmpty()
            if (name.isEmpty()) null else SavedProfile(name, profileChoice(item))
        }.takeLast(QualityProfileDocument.MAX_SAVED)
        return QualityProfileDocument(
            profiles = profiles,
            defaultSeries = stored.defaultSeries?.takeIf { it.isNotBlank() } ?: FIRST_QUALITY_PRESET,
            defaultMovie = stored.defaultMovie?.takeIf { it.isNotBlank() } ?: FIRST_QUALITY_PRESET
        )
    }

    fun encode(document: QualityProfileDocument): String = Gson().toJson(document)

    @Suppress("USELESS_CAST")
    private fun profileChoice(profile: SavedProfile?): QualityChoice =
        (profile?.choice as QualityChoice?)?.normalized() ?: QualityChoice()
}

/**
 * Gson leaves missing fields null even for non-null Kotlin types, so a profile
 * written by an older build is filled from today's defaults instead of crashing.
 */
@Suppress("USELESS_CAST")
internal fun QualityChoice.normalized(): QualityChoice {
    val fallback = QualityChoice()
    return QualityChoice(
        resolution = (resolution as String?)?.takeIf { it.isNotBlank() } ?: fallback.resolution,
        waitHours = waitHours,
        releases = (releases as Set<String>?) ?: fallback.releases,
        hdr = (hdr as String?)?.takeIf { it.isNotBlank() } ?: fallback.hdr,
        dv = (dv as String?)?.takeIf { it.isNotBlank() } ?: fallback.dv,
        atmos = (atmos as String?)?.takeIf { it.isNotBlank() } ?: fallback.atmos,
        language = (language as String?)?.takeIf { it.isNotBlank() } ?: fallback.language,
        maxGb = maxGb,
        checkMinutes = checkMinutes,
        preferDynamicRange = preferDynamicRange,
        allSeasons = allSeasons,
        seasons = (seasons as Set<Int>?) ?: fallback.seasons,
        includeSpecials = includeSpecials,
        onlyNew = onlyNew
    )
}

/** On-device store of the pure [QualityProfileDocument] rules. */
object QualityProfiles {
    fun document(settings: SettingsStore = NativeRuntime.settings): QualityProfileDocument =
        QualityProfileCodec.decode(settings.qualityProfilesJson)

    fun saveDocument(document: QualityProfileDocument, settings: SettingsStore = NativeRuntime.settings) {
        settings.qualityProfilesJson = QualityProfileCodec.encode(document)
    }

    fun saved(settings: SettingsStore = NativeRuntime.settings): List<SavedProfile> = document(settings).saved()

    fun names(settings: SettingsStore = NativeRuntime.settings): List<String> = document(settings).names()

    fun resolve(name: String, settings: SettingsStore = NativeRuntime.settings): QualityChoice? =
        document(settings).resolve(name)

    fun nameFor(choice: QualityChoice, settings: SettingsStore = NativeRuntime.settings): String =
        document(settings).nameFor(choice)

    fun defaultName(kind: String, settings: SettingsStore = NativeRuntime.settings): String =
        document(settings).defaultName(kind)

    fun choiceFor(kind: String, settings: SettingsStore = NativeRuntime.settings): QualityChoice =
        document(settings).choiceFor(kind)

    fun applyProfile(
        name: String,
        current: QualityChoice,
        settings: SettingsStore = NativeRuntime.settings
    ): QualityChoice = document(settings).appliedTo(name, current)

    fun save(name: String, choice: QualityChoice, settings: SettingsStore = NativeRuntime.settings) {
        saveDocument(document(settings).withSaved(name, choice), settings)
    }

    fun setDefault(name: String, kind: String, settings: SettingsStore = NativeRuntime.settings) {
        saveDocument(document(settings).withDefault(name, kind), settings)
    }

    fun delete(name: String, settings: SettingsStore = NativeRuntime.settings) {
        saveDocument(document(settings).deleted(name), settings)
    }

    fun rename(from: String, to: String, settings: SettingsStore = NativeRuntime.settings): Boolean {
        val current = document(settings)
        val next = current.renamed(from, to)
        if (next == current) return false
        saveDocument(next, settings)
        return true
    }

    /** Copies a preset or profile, returning the new name, or null when it cannot. */
    fun duplicate(name: String, settings: SettingsStore = NativeRuntime.settings): String? {
        val current = document(settings)
        val choice = current.resolve(name) ?: return null
        val copy = current.copyNameOf(name)
        val next = current.withSaved(copy, choice)
        if (next == current) return null
        saveDocument(next, settings)
        return copy
    }
}

/** Human sentence describing exactly what the rule will accept. */
fun QualityChoice.summary(kind: String = "series"): String {
    val parts = mutableListOf<String>()
    parts += when (resolution) {
        WatchModes.RESOLUTION_2160_ONLY -> "4K only"
        WatchModes.RESOLUTION_1080_ONLY -> "1080p only"
        else -> "4K preferred"
    }
    val dynamic = when {
        hdr == WatchModes.MODE_MANDATORY && dv == WatchModes.MODE_MANDATORY -> "DV+HDR required"
        preferDynamicRange -> "DV > HDR > SDR first"
        hdr == WatchModes.MODE_ANY && dv == WatchModes.MODE_ANY -> "any dynamic range"
        else -> "DV > HDR > SDR preferred"
    }
    parts += dynamic
    if (resolution == WatchModes.RESOLUTION_2160_PREFERRED && waitHours > 0) parts += "1080p after ${waitLabel(waitHours)}"
    if (releases.isNotEmpty()) parts += releases.sorted().joinToString("/")
    maxGb?.let { parts += "max ${it.toInt()} GB/${when(kind){"movie"->"movie";"series"->"episode";else->"release"}}" }
    when (language) {
        WatchModes.LANG_HUN_MANDATORY -> parts += "Hungarian required"
        WatchModes.LANG_HUN_PREFERRED -> parts += "Hungarian preferred"
        WatchModes.LANG_ORIGINAL -> parts += "original audio"
    }
    if (atmos == WatchModes.MODE_MANDATORY) parts += "Atmos required"
    return parts.joinToString(" · ")
}

private fun waitLabel(hours: Int): String = when {
    hours >= 168 -> "1 week"
    hours >= 48 -> "${hours / 24} days"
    hours >= 24 -> "1 day"
    else -> "$hours h"
}

/** Mirrors the server's warn_implausible rules so the sheet warns before saving. */
fun QualityChoice.warnings(): List<String> = buildList {
    if (resolution == WatchModes.RESOLUTION_2160_ONLY && maxGb != null && maxGb < 3.0)
        add("4K releases are rarely under 3 GB; this size cap may never match.")
    if (resolution in setOf(WatchModes.RESOLUTION_2160_ONLY, WatchModes.RESOLUTION_2160_PREFERRED) &&
        releases == setOf(WatchModes.RELEASE_WEBRIP))
        add("Only WEBRip in 4K is unusual; most 4K releases are WEB-DL or Remux.")
    if (hdr == WatchModes.MODE_MANDATORY && dv == WatchModes.MODE_MANDATORY)
        add("Requiring both HDR and Dolby Vision rejects most releases; prefer one and prefer the other.")
    if (language == WatchModes.LANG_HUN_MANDATORY && atmos == WatchModes.MODE_MANDATORY)
        add("Hungarian dub with Atmos is rare; waits may be long.")
    if (atmos == WatchModes.MODE_MANDATORY && maxGb != null && maxGb < 2.0)
        add("Atmos material is larger than 2 GB in practice.")
    if (maxGb != null && maxGb < 1.0)
        add("A cap under 1 GB excludes almost every release.")
    if (releases.isEmpty())
        add("Choose at least one release type.")
}

/** Build the rule payload for a follow action, using this quality choice. */
fun QualityChoice.toRule(media: MediaItem, kind: String, existing: WatchRuleModel? = null): WatchRuleModel? {
    val imdb = media.imdbId?.takeIf { it.matches(Regex("tt\\d{3,12}")) }
        ?: media.id.takeIf { it.matches(Regex("tt\\d{3,12}")) }
        ?: return null
    val key = if (kind == "movie") "imdb:$imdb" else (WatchRules.seriesKeyOf(media) ?: "imdb:$imdb")
    return WatchRuleModel(
        ruleId = watchRuleIdFor(key),
        kind = if (kind == "movie") "movie" else "series",
        seriesImdb = imdb,
        seriesName = media.name,
        enabled = true,
        paused = false,
        poster = media.poster ?: existing?.poster,
        watchedSeasons = if (kind == "movie" || allSeasons) emptyList() else seasons.toList().sorted(),
        includeSpecials = includeSpecials && kind != "movie",
        onlyNewEpisodes = onlyNew && kind != "movie",
        resolutionMode = resolution,
        resolutionWaitHours = if (resolution == WatchModes.RESOLUTION_2160_ONLY) 0 else waitHours,
        releaseTypes = releases.toList().sorted(),
        hdrMode = hdr, dvMode = dv, atmosMode = atmos, languageMode = language,
        maxEpisodeGb = maxGb,
        checkMinutes = checkMinutes,
        preferDynamicRange = preferDynamicRange
    )
}
