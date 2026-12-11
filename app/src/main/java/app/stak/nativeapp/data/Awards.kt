package app.stak.nativeapp.data

/**
 * MDBList gives the awards as one sentence, e.g.
 * "Won: Best Cinematography (Oscars, 2011). Plus 3 more Oscars, 4 Golden Globes, 8 Emmys".
 * The details block wants a compact per-organisation count, so this reader turns the sentence
 * into wins, without inventing an organisation the text never names.
 */
data class AwardCount(val organisation: String, val count: Int, val year: Int? = null)

private data class AwardOrganisation(val canonical: String, val pattern: Regex)

/** Order matters: a longer name must win over its shorter form. */
private val organisations = listOf(
    AwardOrganisation("Golden Globes", Regex("\\bgolden\\s+globes?\\b", RegexOption.IGNORE_CASE)),
    AwardOrganisation("Critics' Choice", Regex("\\bcritics'?\\s+choice\\b", RegexOption.IGNORE_CASE)),
    AwardOrganisation("SAG Awards", Regex("\\b(sag|screen\\s+actors\\s+guild)\\b", RegexOption.IGNORE_CASE)),
    AwardOrganisation("BAFTAs", Regex("\\bbaftas?\\b", RegexOption.IGNORE_CASE)),
    AwardOrganisation("Oscars", Regex("\\b(oscars?|academy\\s+awards?)\\b", RegexOption.IGNORE_CASE)),
    AwardOrganisation("Emmys", Regex("\\bemmys?\\b", RegexOption.IGNORE_CASE)),
    AwardOrganisation("Cannes", Regex("\\bcannes\\b", RegexOption.IGNORE_CASE)),
    AwardOrganisation("Venice", Regex("\\b(venice|golden\\s+lion)\\b", RegexOption.IGNORE_CASE)),
    AwardOrganisation("Berlin", Regex("\\b(berlinale|berlin|golden\\s+bear)\\b", RegexOption.IGNORE_CASE)),
    AwardOrganisation("Sundance", Regex("\\bsundance\\b", RegexOption.IGNORE_CASE)),
    AwardOrganisation("Tonys", Regex("\\btonys?\\b", RegexOption.IGNORE_CASE)),
    AwardOrganisation("Grammys", Regex("\\bgrammys?\\b", RegexOption.IGNORE_CASE))
)

private val tallies = Regex("(\\d+)\\s+(?:more\\s+)?([^,.;]*?)(?=\\s+and\\s+|,|;|\\.|$)", RegexOption.IGNORE_CASE)
private val parenthesised = Regex("\\(([^)]*?)(?:,\\s*(\\d{4}))?\\)")

private fun organisationOf(text: String): String? =
    organisations.firstOrNull { it.pattern.containsMatchIn(text) }?.canonical

/**
 * Reads the sentence into per-organisation counts. Names are only taken from the text, so an
 * unknown award stays out of the rows and shows up in the sentence instead.
 */
fun parseAwards(sentence: String?): List<AwardCount> {
    val text = sentence?.trim()?.takeIf { it.isNotEmpty() } ?: return emptyList()
    val wins = linkedMapOf<String, AwardCount>()

    fun add(organisation: String, count: Int, year: Int? = null) {
        if (count <= 0) return
        val existing = wins[organisation]
        wins[organisation] = when {
            existing == null -> AwardCount(organisation, count, year)
            else -> existing.copy(count = existing.count + count, year = existing.year ?: year)
        }
    }

    // The win itself: "Best X (Oscars, 2011)" carries the organisation and the year.
    parenthesised.findAll(text).forEach { match ->
        val inner = match.groupValues[1]
        val organisation = organisationOf(inner) ?: return@forEach
        add(organisation, 1, match.groupValues[2].toIntOrNull())
    }

    // Every other tally: "3 more Oscars", "4 Golden Globes", "8 Emmys". A year in parentheses
    // never matches because the number has to be followed by a space.
    tallies.findAll(text).forEach { match ->
        val count = match.groupValues[1].toIntOrNull() ?: return@forEach
        val organisation = organisationOf(match.groupValues[2]) ?: return@forEach
        add(organisation, count)
    }

    return wins.values.sortedWith(compareByDescending<AwardCount> { it.count }.thenBy { it.organisation })
}

/**
 * The sentence without the leading tally, for the muted line under the rows. Returns null when
 * nothing would be left to read.
 */
fun awardSentence(sentence: String?): String? {
    val text = sentence?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return text.removePrefix("Won:").trim().takeIf { it.isNotEmpty() }
}
