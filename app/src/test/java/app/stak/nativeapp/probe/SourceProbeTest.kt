package app.stak.nativeapp.probe

import app.stak.nativeapp.data.catalog.ProviderQuery
import app.stak.nativeapp.data.catalog.ProviderRelease
import app.stak.nativeapp.data.catalog.SOURCE_PROVIDERS
import app.stak.nativeapp.data.catalog.TRUSTED_GROUPS
import app.stak.nativeapp.data.catalog.providerMatches
import app.stak.nativeapp.data.catalog.releaseFacts
import app.stak.nativeapp.data.catalog.releaseTier
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Live probe of the candidate source providers, run before any of it reaches the app UI.
 *
 * Opt-in: only runs with `STAK_PROBE=1`. It queries the real endpoints for a fixed question bank,
 * applies the same matcher and tier rules the app will use, and writes a markdown report to
 * `build/reports/source-probe.md` with per-title tables and the acceptance metrics.
 */
class SourceProbeTest {
    private data class Question(
        val kind: String,
        val title: String,
        val year: String? = null,
        val imdb: String? = null,
        val season: Int? = null,
        val episode: Int? = null
    )

    private val bank = listOf(
        Question("movie", "Dune", "2021", "tt1160419"),
        Question("movie", "Dune Part Two", "2024", "tt15239678"),
        Question("movie", "Oppenheimer", "2023", "tt15398776"),
        Question("movie", "Interstellar", "2014", "tt0816692"),
        Question("movie", "The Godfather", "1972", "tt0068646"),
        Question("movie", "Blade Runner 2049", "2017", "tt1856101"),
        Question("movie", "A Quiet Place Part II", "2021", "tt8332922"),
        Question("movie", "Mad Max Fury Road", "2015", "tt1392190"),
        Question("episode", "Breaking Bad", "2008", "tt0903747", 1, 1),
        Question("episode", "The Boys", "2019", "tt1190634", 4, 1),
        Question("episode", "Severance", "2022", "tt11280740", 2, 1),
        Question("episode", "Silo", "2023", "tt14688458", 2, 1),
        Question("episode", "Breaking Bad", "2008", "tt0903747", 5, 14),
        Question("episode", "The Last of Us", "2023", "tt3581920", 1, 3),
        Question("pack", "The Boys", "2019", "tt1190634", 4, null),
        Question("pack", "Severance", "2022", "tt11280740", 2, null)
    )

    private data class Timed(val releases: List<ProviderRelease>, val millis: Long, val error: String?)

    /** Optional custom bank: `kind|title|year|imdb|season|episode` per line, `#` comments. */
    private fun bankFromFile(): List<Question>? {
        val file = File("build/probe-bank.txt")
        if (!file.exists()) return null
        return file.readLines().mapNotNull { line ->
            val text = line.trim().trimStart('\uFEFF')
            if (text.isEmpty() || text.startsWith("#")) null
            else {
                val parts = text.split("|")
                Question(
                    kind = parts.getOrElse(0) { "movie" }.trim(),
                    title = parts.getOrElse(1) { "" }.trim(),
                    year = parts.getOrNull(2)?.trim()?.takeIf { it.isNotEmpty() },
                    imdb = parts.getOrNull(3)?.trim()?.takeIf { it.isNotEmpty() },
                    season = parts.getOrNull(4)?.toIntOrNull(),
                    episode = parts.getOrNull(5)?.toIntOrNull()
                )
            }
        }.takeIf { it.isNotEmpty() }
    }

    /** Deliberately file-based: a long-lived Gradle daemon keeps its environment, so an env var is not reliable. */
    private fun probeEnabled(): Boolean = File("build/probe.enabled").exists()

    @Test
    fun probe() {
        assumeTrue("Create app/build/probe.enabled to run the live source probe", probeEnabled())
        val client = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(14, TimeUnit.SECONDS)
            .build()

        val report = StringBuilder()
        report.appendLine("# Source probe")
        report.appendLine()
        report.appendLine("| provider | endpoint |")
        report.appendLine("| --- | --- |")
        report.appendLine("| knaben | POST api.knaben.org/v1 |")
        report.appendLine("| apibay | GET apibay.org/q.php |")
        report.appendLine("| torrentscsv | GET torrents-csv.com/service/search |")
        report.appendLine()

        val latencies = mutableMapOf<String, MutableList<Long>>()
        val contributions = mutableMapOf<String, Int>()
        var covered = 0
        var hasT2 = 0
        var hasT1 = 0
        var topFiveTrusted = 0
        var topFiveCount = 0

        val questions = bankFromFile() ?: bank
        runBlocking {
            for (question in questions) {
                val query = ProviderQuery(question.title, question.year, question.imdb, question.season, question.episode)
                val timed = coroutineScope {
                    SOURCE_PROVIDERS.map { provider ->
                        async {
                            val started = System.nanoTime()
                            val result = runCatching { provider.search(client, query) }
                            val millis = (System.nanoTime() - started) / 1_000_000
                            latencies.getOrPut(provider.id) { mutableListOf() } += millis
                            Timed(
                                releases = result.getOrDefault(emptyList()),
                                millis = millis,
                                error = result.exceptionOrNull()?.let { it::class.simpleName + ": " + (it.message ?: "") }
                            )
                        }
                    }.map { it.await() }
                }

                val raw = timed.sumOf { it.releases.size }
                val matched = timed.flatMap { it.releases.filter { release -> providerMatches(query, release) } }
                val unique = matched.distinctBy { it.infoHash }
                unique.forEach { contributions[it.provider] = (contributions[it.provider] ?: 0) + 1 }
                val ranked = unique.sortedWith(compareBy({ releaseTier(it.name) }, { -it.seeders }))

                if (ranked.isNotEmpty()) covered++
                if (ranked.any { releaseTier(it.name) <= 2 }) hasT2++
                if (ranked.any { releaseTier(it.name) <= 1 }) hasT1++
                val top = ranked.take(8)
                if (top.isNotEmpty()) {
                    topFiveCount++
                    if (top.take(5).any { releaseFacts(it.name).group in TRUSTED_GROUPS }) topFiveTrusted++
                }

                val label = buildString {
                    append(question.kind)
                    append(" · ")
                    append(question.title)
                    question.year?.let { append(" (").append(it).append(")") }
                    if (question.season != null) {
                        append(" · S").append(question.season.toString().padStart(2, '0'))
                        question.episode?.let { append("E").append(it.toString().padStart(2, '0')) }
                    }
                }
                report.appendLine("## $label")
                report.appendLine()
                report.appendLine(
                    "raw **$raw** · matched **${matched.size}** · unique **${unique.size}** · " +
                        "T1 ${if (ranked.any { releaseTier(it.name) == 1 }) "yes" else "no"} · " +
                        "T2 ${if (ranked.any { releaseTier(it.name) == 2 }) "yes" else "no"}"
                )
                report.appendLine()
                val failures = timed.filter { it.error != null }
                if (failures.isNotEmpty()) {
                    report.appendLine(failures.joinToString(" · ") { "${it.error} (${it.millis} ms)" })
                    report.appendLine()
                }
                if (top.isEmpty()) {
                    report.appendLine("_no matches_")
                    report.appendLine()
                } else {
                    report.appendLine("| tier | group | res | size | seed | provider | release |")
                    report.appendLine("| --- | --- | --- | --- | --- | --- | --- |")
                    top.forEach { release ->
                        val facts = releaseFacts(release.name)
                        val group = facts.group.orEmpty()
                        val trusted = if (group in TRUSTED_GROUPS) "✓" else ""
                        val size = "%.1f GB".format(Locale.US, release.sizeBytes / 1_073_741_824.0)
                        report.appendLine(
                            "| T${releaseTier(release.name)} | $group$trusted | ${facts.resolution ?: "?"} | $size | ${release.seeders} | ${release.provider} | ${release.name.replace("|", "¦").take(110)} |"
                        )
                    }
                    report.appendLine()
                }
            }
        }

        val total = questions.size
        fun p95(values: List<Long>): Long = values.sorted().let { sorted -> if (sorted.isEmpty()) 0 else sorted[((sorted.size - 1) * 0.95).toInt()] }

        val summary = StringBuilder()
        summary.appendLine()
        summary.appendLine("## Summary")
        summary.appendLine()
        summary.appendLine("| metric | value |")
        summary.appendLine("| --- | --- |")
        summary.appendLine("| titles | $total |")
        summary.appendLine("| coverage (≥1 match) | $covered / $total (${covered * 100 / total}%) |")
        summary.appendLine("| has T2+ | $hasT2 / $total (${hasT2 * 100 / total}%) |")
        summary.appendLine("| has T1 | $hasT1 / $total (${hasT1 * 100 / total}%) |")
        summary.appendLine("| trusted group in top 5 | $topFiveTrusted / $topFiveCount |")
        summary.appendLine()
        summary.appendLine("| provider | p95 latency | matches contributed |")
        summary.appendLine("| --- | --- | --- |")
        latencies.forEach { (provider, values) -> summary.appendLine("| $provider | ${p95(values)} ms | ${contributions[provider] ?: 0} |") }
        report.append(summary)

        val file = File("build/reports/source-probe.md")
        file.parentFile?.mkdirs()
        file.writeText(report.toString())
        println(summary)
        println("report: ${file.absolutePath}")
    }
}
