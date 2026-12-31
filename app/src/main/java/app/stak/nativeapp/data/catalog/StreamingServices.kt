package app.stak.nativeapp.data.catalog

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/** One streaming service pinned on the user's personal shelf. */
data class SelectedService(val providerIds: String, val name: String)

private data class StreamingBrand(val name: String, val pattern: String)

private val streamingBrands = listOf(
    StreamingBrand("Netflix", "^Netflix(?: Standard with Ads)?$"),
    StreamingBrand("HBO Max", "^(?:HBO Max|Max)(?: with Ads)?$"),
    StreamingBrand("Apple TV+", "^Apple TV(?:\\+| Plus)?$"),
    StreamingBrand("Disney+", "^Disney(?:\\+| Plus)$"),
    StreamingBrand("Prime Video", "^(?:Amazon )?Prime Video(?: with Ads)?$"),
    StreamingBrand("Paramount+", "^Paramount(?:\\+| Plus)(?: with Showtime)?$"),
    StreamingBrand("Hulu", "^Hulu$"),
    StreamingBrand("SkyShowtime", "^SkyShowtime$"),
)

private fun StreamingBrand.matches(name: String): Boolean =
    Regex(pattern, RegexOption.IGNORE_CASE).matches(name.trim())

/** Groups regional TMDb providers into the main brands (regional variants collapse into one). */
fun featuredServices(providers: List<DiscoveryOption>): List<DiscoveryOption> =
    streamingBrands.mapNotNull { brand ->
        val matched = providers.filter { brand.matches(it.name) }
        if (matched.isEmpty()) null
        else DiscoveryOption(
            id = matched.map { it.id }.distinct().joinToString("|"),
            name = brand.name,
            logo = matched.firstNotNullOfOrNull { it.logo },
        )
    }

/** Every selectable service in the region: grouped brands first, then unbranded providers A–Z. */
fun serviceChoices(providers: List<DiscoveryOption>): List<DiscoveryOption> {
    val featured = featuredServices(providers)
    val unbranded = providers
        .filter { option -> streamingBrands.none { it.matches(option.name) } }
        .sortedBy { it.name.lowercase() }
    return featured + unbranded
}

fun combinedProviderIds(selected: List<SelectedService>): String =
    selected.flatMap { it.providerIds.split('|') }
        .filter { it.matches(Regex("\\d+")) }
        .distinct()
        .joinToString("|")

object StreamingServicesCodec {
    private val gson = Gson()
    private val listType = object : TypeToken<List<SelectedService>>() {}.type
    private val ids = Regex("\\d+(\\|\\d+)*")

    fun decode(raw: String?): List<SelectedService> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val parsed: List<SelectedService>? = gson.fromJson(raw, listType)
            parsed.orEmpty()
                .filter { it.providerIds.matches(ids) && it.name.isNotBlank() }
                .map { it.copy(name = it.name.trim().take(60)) }
                .distinctBy { it.providerIds }
                .take(12)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encode(list: List<SelectedService>): String = gson.toJson(list.take(12))
}
