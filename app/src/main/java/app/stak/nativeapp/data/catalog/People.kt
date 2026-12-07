package app.stak.nativeapp.data.catalog
import com.google.gson.JsonObject
import java.text.Normalizer
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.net.array
import app.stak.nativeapp.data.net.DirectCatalog
import app.stak.nativeapp.data.net.number
import app.stak.nativeapp.data.net.objects
import app.stak.nativeapp.data.net.text

/**
 * Person search and the person page, built from TMDb.
 *
 * The page only shows what the person is actually known for. Array order and popularity from
 * TMDb are not enough on their own: a director "appearing as himself" on a talk show, a thanks
 * credit or a one-scene cameo must not sit next to their films. [mapPersonPage] groups every
 * credit into one department, drops the noise and keeps the rest sorted by how much it matters.
 */
data class PersonSummary(
    val id: String,
    val name: String,
    val department: String,
    val profile: String?,
    val knownFor: String,
    val popularity: Double,
)

/** Header facts of a person page. */
data class PersonProfile(
    val id: String,
    val name: String,
    val department: String,
    val birthday: String?,
    val deathday: String?,
    val placeOfBirth: String?,
    val profile: String?,
    val biography: String? = null,
    val alsoKnownAs: List<String> = emptyList(),
    val imdbId: String? = null,
    val homepage: String? = null,
)

/**
 * One filmography row. [department] is the strongest thing the person did on that title;
 * [character] is only set for acting work and is what the row shows after the year.
 */
data class PersonCredit(
    val item: MediaItem,
    val department: String,
    val roles: List<String>,
    val character: String?,
    val year: String,
    val order: Int,
    val score: Double,
    val episodes: Int? = null,
)

/** A career overview computed from the visible credits, so no extra request is needed. */
data class PersonStats(
    val credits: Int,
    val films: Int,
    val series: Int,
    val leadRoles: Int,
    val firstYear: Int?,
    val lastYear: Int?,
    val busiestYear: Int?,
    val busiestCount: Int,
    val decades: List<Pair<String, Int>>,
)

data class PersonRole(val id: String, val label: String, val count: Int)

data class PersonPage(
    val profile: PersonProfile,
    val roles: List<PersonRole>,
    val knownFor: List<PersonCredit>,
    val creditsByRole: Map<String, List<PersonCredit>>,
    val appearances: List<PersonCredit>,
    val stats: PersonStats,
)

internal const val Acting = "acting"
internal const val Directing = "directing"
internal const val Writing = "writing"
internal const val Producing = "producing"
internal const val Appearance = "appearance"

private val RoleLabels = mapOf(
    Acting to "ACTING",
    Directing to "DIRECTING",
    Writing to "WRITING",
    Producing to "PRODUCING",
    Appearance to "APPEARANCES",
)

private val RoleOrder = listOf(Acting, Directing, Writing, Producing)

/** Crew jobs that count as real work on a title. Everything else (thanks, novel, songs) is noise. */
private val CrewJobs = mapOf(
    "Director" to Directing,
    "Writer" to Writing,
    "Screenplay" to Writing,
    "Story" to Writing,
    "Teleplay" to Writing,
    "Creator" to Writing,
    "Producer" to Producing,
    "Executive Producer" to Producing,
)

/** Self appearances never count as acting; they live in the collapsed appearances list. */
private val SelfCharacters = listOf("self", "himself", "herself", "themselves", "archive", "themself")

/** Small portrait for a search row. */
internal fun personThumb(path: String?): String? = personImage(path, "w185")

/** Larger portrait for the person page header. */
internal fun personPortrait(path: String?): String? = personImage(path, "w342")

private fun personImage(path: String?, size: String): String? {
    val clean = path?.trim()?.takeIf { it.isNotBlank() } ?: return null
    return "https://image.tmdb.org/t/p/$size" + if (clean.startsWith("/")) clean else "/$clean"
}

internal fun mapPersonSummary(json: JsonObject): PersonSummary? {
    val id = json.text("id")?.takeIf { it.isNotBlank() } ?: return null
    val name = json.text("name")?.takeIf { it.isNotBlank() } ?: return null
    val known = json.objects("known_for")
        .mapNotNull { it.text("title") ?: it.text("name") }
        .take(2)
        .joinToString(", ")
    return PersonSummary(
        id = id,
        name = name,
        department = json.text("known_for_department")?.takeIf { it.isNotBlank() } ?: "Acting",
        profile = personThumb(json.text("profile_path")),
        knownFor = known,
        popularity = json.number("popularity") ?: 0.0,
    )
}

internal fun mapPersonProfile(id: String, json: JsonObject): PersonProfile = PersonProfile(
    id = id,
    name = json.text("name").orEmpty(),
    department = json.text("known_for_department")?.takeIf { it.isNotBlank() } ?: "Acting",
    birthday = json.text("birthday"),
    deathday = json.text("deathday"),
    placeOfBirth = json.text("place_of_birth"),
    profile = personPortrait(json.text("profile_path")),
    biography = json.text("biography")?.trim()?.takeIf { it.isNotBlank() }?.take(4000),
    alsoKnownAs = json.getAsJsonArray("also_known_as")
        ?.mapNotNull { value -> value.takeIf { it.isJsonPrimitive }?.asString?.trim()?.takeIf { it.isNotBlank() } }
        ?.distinct()
        ?.take(3)
        .orEmpty(),
    imdbId = json.text("imdb_id")?.takeIf { it.matches(Regex("nm\\d+")) },
    homepage = json.text("homepage")?.trim()?.takeIf { it.startsWith("http://") || it.startsWith("https://") },
)

/**
 * Loose name match for the PEOPLE tab: every query token must appear in the name. A single
 * token of four or more letters may be one typo away. Diacritics and case are ignored, so
 * "villeneuve", "Villeneuve" and "villeneuve." behave the same.
 */
internal fun personNameMatches(query: String, name: String): Boolean {
    val wanted = normalizeName(query).split(' ').filter { it.isNotBlank() }
    if (wanted.isEmpty()) return false
    val tokens = normalizeName(name).split(' ').filter { it.isNotBlank() }
    if (tokens.isEmpty()) return false
    return wanted.all { term ->
        tokens.any { it == term } ||
            tokens.any { it.startsWith(term) } ||
            (wanted.size == 1 && term.length >= 4 && tokens.any { editDistanceAtMost(term, it, 1) })
    }
}

private fun normalizeName(value: String): String =
    Normalizer.normalize(value.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .replace(Regex("[^a-z0-9 ]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

private fun editDistanceAtMost(a: String, b: String, limit: Int): Boolean {
    if (kotlin.math.abs(a.length - b.length) > limit) return false
    var previous = IntArray(b.length + 1) { it }
    var current = IntArray(b.length + 1)
    for (i in 1..a.length) {
        current[0] = i
        var rowMin = current[0]
        for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            current[j] = minOf(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + cost)
            rowMin = minOf(rowMin, current[j])
        }
        if (rowMin > limit) return false
        val swap = previous; previous = current; current = swap
    }
    return previous[b.length] <= limit
}

private data class Draft(
    val item: MediaItem,
    val departments: MutableSet<String>,
    val roles: MutableSet<String>,
    var character: String? = null,
    var order: Int = Int.MAX_VALUE,
    var score: Double = 0.0,
    var episodes: Int? = null,
)

/**
 * Builds the page from `/person/{id}` and `/combined_credits`.
 *
 * Rules, in order:
 * 1. Self appearances (Self/Himself/Archive...) never count as acting.
 * 2. Crew work only counts for directing, writing and producing; thanks/novel/songs do not.
 * 3. For people who are not actors, a one-scene cameo is treated as an appearance.
 * 4. One row per title, with the roles merged ("Director · Writer").
 * 5. "Known for" is the primary role's six highest-scoring titles.
 */
internal fun mapPersonPage(id: String, profileJson: JsonObject, creditsJson: JsonObject): PersonPage {
    val profile = mapPersonProfile(id, profileJson)
    val primary = departmentOf(profile.department)
    val drafts = linkedMapOf<String, Draft>()

    fun draft(json: JsonObject, type: String): Draft? {
        val item = runCatching { DirectCatalog.tmdbItem(json, type) }.getOrNull() ?: return null
        val key = "${item.type}:${item.mediaKey}"
        return drafts.getOrPut(key) { Draft(item, mutableSetOf(), mutableSetOf()) }
    }

    creditsJson.objects("cast").forEach { json ->
        val type = mediaType(json) ?: return@forEach
        val draft = draft(json, type) ?: return@forEach
        val character = json.text("character")?.trim()?.takeIf { it.isNotBlank() }
        val order = json.number("order")?.toInt() ?: Int.MAX_VALUE
        draft.order = minOf(draft.order, order)
        draft.score = maxOf(draft.score, scoreOf(json))
        val episodes = json.number("episode_count")?.toInt()?.takeIf { it > 0 }
        if (episodes != null && (draft.episodes == null || episodes > draft.episodes!!)) draft.episodes = episodes
        if (isSelfCharacter(character)) {
            draft.departments += Appearance
        } else {
            draft.departments += Acting
            draft.roles += "Actor"
            if (draft.character.isNullOrBlank()) draft.character = character
        }
    }

    creditsJson.objects("crew").forEach { json ->
        val type = mediaType(json) ?: return@forEach
        val job = json.text("job")?.trim().orEmpty()
        val department = CrewJobs[job] ?: return@forEach
        val draft = draft(json, type) ?: return@forEach
        draft.departments += department
        draft.roles += job
        draft.score = maxOf(draft.score, scoreOf(json))
    }

    val credits = drafts.values.mapNotNull { draft ->
        val department = strongest(draft.departments, primary, draft.order) ?: return@mapNotNull null
        PersonCredit(
            item = draft.item,
            department = department,
            roles = draft.roles.filter { it != "Actor" }.distinct().sorted(),
            character = draft.character.takeIf { department == Acting },
            year = draft.item.year.orEmpty().take(4),
            order = draft.order,
            score = draft.score,
            episodes = draft.episodes,
        )
    }

    val byDepartment = credits.groupBy { it.department }
    val appearances = (byDepartment[Appearance].orEmpty()).sortedByDescending { it.score }
    val visible = RoleOrder.mapNotNull { role ->
        val rows = byDepartment[role]?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        role to rows.sortedByDescending { it.score }
    }.toMap()

    val roles = RoleOrder.mapNotNull { role ->
        val rows = visible[role] ?: return@mapNotNull null
        PersonRole(role, RoleLabels.getValue(role), rows.size)
    }.sortedWith(compareBy({ RoleOrder.indexOf(it.id) }, { -it.count }))
        .sortedBy { role -> if (role.id == primary) -1 else RoleOrder.indexOf(role.id) }

    val knownFor = (visible[primary] ?: visible.values.firstOrNull().orEmpty())
        .take(6)

    val stats = personStats(visible.values.flatten())

    return PersonPage(profile, roles, knownFor, visible, appearances, stats)
}

/** Career overview built from the visible credits; appearances are not counted. */
internal fun personStats(credits: List<PersonCredit>): PersonStats {
    if (credits.isEmpty()) return PersonStats(0, 0, 0, 0, null, null, null, 0, emptyList())
    val years = credits.mapNotNull { it.year.toIntOrNull() }
    val first = years.minOrNull()
    val last = years.maxOrNull()
    val byYear = years.groupingBy { it }.eachCount()
    val busiest = byYear.entries.maxWithOrNull(compareBy({ it.value }, { it.key }))
    val decades = buildList {
        val start = first?.let { it / 10 * 10 } ?: 0
        val end = last ?: return@buildList
        var decade = start
        while (decade <= end) {
            val count = years.count { it in decade..(decade + 9) }
            if (count > 0) add("${decade}s" to count)
            decade += 10
        }
    }.takeLast(6)
    return PersonStats(
        credits = credits.size,
        films = credits.count { it.item.type != "series" },
        series = credits.count { it.item.type == "series" },
        leadRoles = credits.count { it.department == Acting && it.order in 0..3 },
        firstYear = first,
        lastYear = last,
        busiestYear = busiest?.key,
        busiestCount = busiest?.value ?: 0,
        decades = decades,
    )
}

/** POPULAR keeps the score order; NEWEST orders by year and then by score. */
internal fun sortedPersonCredits(credits: List<PersonCredit>, newestFirst: Boolean): List<PersonCredit> =
    if (!newestFirst) credits
    else credits.sortedWith(
        compareByDescending<PersonCredit> { it.year.toIntOrNull() ?: -1 }.thenByDescending { it.score }
    )

/** Year sections for the NEWEST view; credits without a year land in a closing TBA group. */
internal fun personYearGroups(credits: List<PersonCredit>): List<Pair<String, List<PersonCredit>>> =
    credits.groupBy { it.year.takeIf { year -> year.toIntOrNull() != null } ?: "TBA" }
        .entries
        .sortedWith { a, b -> (b.key.toIntOrNull() ?: -1).compareTo(a.key.toIntOrNull() ?: -1) }
        .map { it.key to it.value }

/** ALL keeps every title, otherwise the credit has to be of the selected media type. */
internal fun filterPersonCredits(credits: List<PersonCredit>, type: String): List<PersonCredit> =
    if (type == "movie" || type == "series") credits.filter { it.item.type == type } else credits

private fun mediaType(json: JsonObject): String? = when (json.text("media_type")) {
    "movie" -> "movie"
    "tv" -> "series"
    else -> null
}

private fun scoreOf(json: JsonObject): Double {
    val popularity = json.number("popularity") ?: 0.0
    val votes = json.number("vote_count") ?: 0.0
    return popularity + kotlin.math.ln(1.0 + votes) * 6.0
}

private fun isSelfCharacter(character: String?): Boolean {
    val value = character?.lowercase()?.trim() ?: return false
    return SelfCharacters.any { value == it || value.startsWith("$it ") || value.startsWith("$it-") }
}

private fun departmentOf(department: String): String = when (department.lowercase()) {
    "acting" -> Acting
    "directing" -> Directing
    "writing" -> Writing
    "production" -> Producing
    else -> Acting
}

/**
 * A title's strongest department. Directing beats writing, writing beats acting. An acting
 * credit only stays visible for a non-actor when it is a real part (billing order <= 10).
 */
private fun strongest(departments: Set<String>, primary: String, order: Int): String? {
    if (Directing in departments) return Directing
    if (Writing in departments) return Writing
    if (Producing in departments) return Producing
    if (Acting in departments) {
        if (primary != Acting && order > 10) return Appearance
        return Acting
    }
    if (Appearance in departments) return Appearance
    return null
}
