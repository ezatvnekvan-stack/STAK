@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.catalog.DiscoverFilters
import app.stak.nativeapp.data.catalog.SelectedService
import app.stak.nativeapp.data.catalog.discoverDecades
import app.stak.nativeapp.data.catalog.discoverEpisodeMinimums
import app.stak.nativeapp.data.catalog.discoverEpisodeRuntimes
import app.stak.nativeapp.data.catalog.discoverImdbMinimums
import app.stak.nativeapp.data.catalog.discoverMediaTypes
import app.stak.nativeapp.data.catalog.discoverMonetizationOptions
import app.stak.nativeapp.data.catalog.discoverMovieRuntimes
import app.stak.nativeapp.data.catalog.discoverSeriesStatus
import app.stak.nativeapp.data.catalog.discoverSeriesTypes
import app.stak.nativeapp.data.catalog.discoverSorts
import app.stak.nativeapp.data.catalog.discoverTmdbMinimums
import app.stak.nativeapp.data.catalog.discoverVotesMinimums
import app.stak.nativeapp.data.catalog.serviceChoices
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import java.util.Locale

private fun runtimeKey(min: String, max: String): String = when {
    min.isEmpty() && max.isEmpty() -> ""
    min.isEmpty() -> "≤$max"
    max.isEmpty() -> "$min+"
    else -> "$min-$max"
}

private fun runtimePair(key: String): Pair<String, String> {
    if (key.isEmpty()) return "" to ""
    if (key.startsWith("≤")) return "" to key.drop(1)
    if (key.endsWith("+")) return key.dropLast(1) to ""
    val parts = key.split('-')
    return (parts.getOrNull(0) ?: "") to (parts.getOrNull(1) ?: "")
}

@Composable
fun DiscoverFilterSheet(
    initial: DiscoverFilters,
    options: DiscoverFilterOptions,
    region: String,
    lockedServiceName: String? = null,
    myServices: List<SelectedService> = emptyList(),
    onDismiss: () -> Unit,
    onApply: (DiscoverFilters) -> Unit,
) {
    var draft by remember(initial) { mutableStateOf(initial) }
    var languageQuery by remember { mutableStateOf("") }
    val validation = draft.validationError()
    val choices = remember(options.services) { serviceChoices(options.services) }
    val myServiceIds = remember(myServices) {
        myServices.flatMap { it.providerIds.split('|') }.filter { it.matches(Regex("\\d+")) }.toSet()
    }
    val languages = remember(languageQuery, draft.language) {
        val all = (Locale.getISOLanguages().toList() + listOf(draft.language).filter { it.isNotBlank() })
            .distinct()
            .map { code -> code to "${Locale(code).getDisplayLanguage(Locale.ENGLISH)} · ${code.uppercase()}" }
            .sortedBy { it.second }
        all.filter {
            it.first == draft.language ||
                it.second.contains(languageQuery.trim(), true) ||
                it.first.contains(languageQuery.trim(), true)
        }
    }
    val countries = remember(draft.country) {
        val all = (Locale.getISOCountries().toList() + listOf(draft.country).filter { it.isNotBlank() })
            .distinct()
            .map { code -> code to "${Locale("", code).getDisplayCountry(Locale.ENGLISH)} · $code" }
            .sortedBy { it.second }
        listOf("" to "Any country") + all
    }
    val locked = lockedServiceName != null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = StakSurface2,
        contentColor = StakText,
        dragHandle = null,
    ) {
        SmoothDialogWindow()
        Column(Modifier.fillMaxWidth().fillMaxHeight(.94f)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Filters", fontFamily = DisplayFont, fontWeight = FontWeight.Black, fontSize = 22.sp, lineHeight = 26.sp, color = StakText)
                    Text(
                        if (locked) lockedServiceName!!.uppercase() + " · " + region else "REGION · $region",
                        fontFamily = TextFont, fontSize = 9.sp, letterSpacing = .7.sp, color = StakTextMuted,
                    )
                }
                Text(
                    "RESET",
                    fontFamily = TextFont, fontSize = 9.sp, letterSpacing = .8.sp,
                    color = if (draft.activeCount() == 0) StakTextFaint else StakText,
                    modifier = Modifier.heightIn(min = 40.dp)
                        .clickable(enabled = draft.activeCount() > 0, role = Role.Button) {
                            draft = DiscoverFilters(type = draft.type, sort = draft.sort)
                        }
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                )
                StakIconButton(onDismiss) { Icon(Lucide.X, "Close filters", tint = StakText, modifier = Modifier.size(18.dp)) }
            }
            StakHairline()
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterSection("Content type") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        discoverMediaTypes.filter { !(locked && it.first == "all") }.forEach { (id, label) ->
                            SheetChip(label, draft.type == id, { draft = draft.copy(type = id) })
                        }
                    }
                }

                if (!locked) {
                    FilterSection("Streaming services") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            if (myServiceIds.isNotEmpty()) {
                                val onMyShelf = draft.services == myServiceIds
                                SheetChip("My services", onMyShelf, {
                                    draft = draft.copy(services = if (onMyShelf) emptySet() else myServiceIds)
                                })
                            }
                            if (draft.services.isNotEmpty()) {
                                SheetChip("Any service", false, { draft = draft.copy(services = emptySet()) })
                            }
                        }
                        if (choices.isEmpty()) {
                            Text("Services are still loading. They appear here once the region list is ready.", fontFamily = TextFont, fontSize = 10.sp, lineHeight = 16.sp, color = StakTextMuted)
                        } else {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                                choices.forEach { option ->
                                    val ids = option.id.split('|').filter { it.matches(Regex("\\d+")) }.toSet()
                                    val on = ids.isNotEmpty() && ids.all { it in draft.services }
                                    SheetChip(option.name, on, {
                                        draft = draft.copy(services = if (on) draft.services - ids else draft.services + ids)
                                    })
                                }
                            }
                        }
                    }
                }

                FilterSection("Availability") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        discoverMonetizationOptions.forEach { (id, label) ->
                            val on = id in draft.monetization
                            SheetChip(label, on, {
                                val next = if (on) draft.monetization - id else draft.monetization + id
                                if (next.isNotEmpty()) draft = draft.copy(monetization = next)
                            })
                        }
                    }
                }

                val genreNames = options.genreNames
                if (genreNames.isNotEmpty()) {
                    FilterSection("Genres") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            genreNames.forEach { name ->
                                val on = name in draft.genres
                                SheetChip(name, on, {
                                    draft = draft.copy(genres = if (on) draft.genres - name else draft.genres + name)
                                })
                            }
                        }
                        if (draft.genres.size > 1) {
                            ToggleRow("Match all selected genres", draft.genreMatchAll) { draft = draft.copy(genreMatchAll = it) }
                        }
                    }
                }

                FilterSection("Ratings") {
                    Text("IMDb rating · minimum", fontFamily = TextFont, fontSize = 9.5.sp, color = StakTextMuted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        discoverImdbMinimums.forEach { (value, label) ->
                            SheetChip(label, draft.imdbMin == value, { draft = draft.copy(imdbMin = value) })
                        }
                    }
                    Text(
                        "Checked against the daily IMDb dataset; titles without a rating are hidden.",
                        fontFamily = TextFont, fontSize = 9.5.sp, lineHeight = 15.sp, color = StakTextFaint,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("TMDb score · minimum", fontFamily = TextFont, fontSize = 9.5.sp, color = StakTextMuted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        discoverTmdbMinimums.forEach { (value, label) ->
                            SheetChip(label, draft.tmdbMin == value, { draft = draft.copy(tmdbMin = value) })
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Votes · minimum", fontFamily = TextFont, fontSize = 9.5.sp, color = StakTextMuted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        discoverVotesMinimums.forEach { (value, label) ->
                            SheetChip(label, draft.votesMin == value, { draft = draft.copy(votesMin = value) })
                        }
                    }
                }

                if (draft.type != "movie") {
                    FilterSection("Series type") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            discoverSeriesTypes.forEach { (value, label) ->
                                SheetChip(label, draft.seriesType == value, { draft = draft.copy(seriesType = value) })
                            }
                        }
                    }
                    FilterSection("Series status") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            discoverSeriesStatus.forEach { (value, label) ->
                                SheetChip(label, draft.status == value, { draft = draft.copy(status = value) })
                            }
                        }
                    }
                    FilterSection("Seasons") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            val preset = when {
                                draft.seasonsMin == "1" && draft.seasonsMax == "1" -> "1"
                                draft.seasonsMin == "2" && draft.seasonsMax == "4" -> "2-4"
                                draft.seasonsMin == "5" && draft.seasonsMax.isEmpty() -> "5+"
                                else -> ""
                            }
                            listOf("1" to "1 season", "2-4" to "2–4", "5+" to "5+").forEach { (key, label) ->
                                SheetChip(label, preset == key, {
                                    draft = when (key) {
                                        "1" -> if (preset == "1") draft.copy(seasonsMin = "", seasonsMax = "") else draft.copy(seasonsMin = "1", seasonsMax = "1")
                                        "2-4" -> if (preset == "2-4") draft.copy(seasonsMin = "", seasonsMax = "") else draft.copy(seasonsMin = "2", seasonsMax = "4")
                                        else -> if (preset == "5+") draft.copy(seasonsMin = "", seasonsMax = "") else draft.copy(seasonsMin = "5", seasonsMax = "")
                                    }
                                })
                            }
                        }
                        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Exact range", fontFamily = TextFont, fontSize = 9.5.sp, color = StakTextMuted, modifier = Modifier.weight(1f))
                            NumberStepper(draft.seasonsMin) { draft = draft.copy(seasonsMin = it) }
                            Text("–", fontFamily = TextFont, fontSize = 11.sp, color = StakTextMuted)
                            NumberStepper(draft.seasonsMax) { draft = draft.copy(seasonsMax = it) }
                        }
                    }
                    FilterSection("Episodes") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            discoverEpisodeMinimums.forEach { (value, label) ->
                                SheetChip(label, draft.episodesMin == value, { draft = draft.copy(episodesMin = value) })
                            }
                        }
                    }
                    FilterSection("Episode runtime") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            val current = runtimeKey(draft.runtimeMin, draft.runtimeMax)
                            discoverEpisodeRuntimes.forEach { (key, label) ->
                                SheetChip(label, current == key, {
                                    val (min, max) = runtimePair(key)
                                    draft = draft.copy(runtimeMin = min, runtimeMax = max)
                                })
                            }
                        }
                    }
                    if (options.tvRatings.isNotEmpty()) {
                        FilterSection("Series age rating") {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                                options.tvRatings.forEach { rating ->
                                    SheetChip(rating, draft.tvRating == rating, {
                                        draft = draft.copy(tvRating = if (draft.tvRating == rating) "" else rating)
                                    })
                                }
                            }
                        }
                    }
                }

                if (draft.type != "series") {
                    FilterSection("Movie runtime") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            val current = runtimeKey(draft.runtimeMin, draft.runtimeMax)
                            discoverMovieRuntimes.forEach { (key, label) ->
                                SheetChip(label, current == key, {
                                    val (min, max) = runtimePair(key)
                                    draft = draft.copy(runtimeMin = min, runtimeMax = max)
                                })
                            }
                        }
                    }
                    if (options.movieRatings.isNotEmpty()) {
                        FilterSection("Movie age rating") {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                                options.movieRatings.forEach { rating ->
                                    SheetChip(rating, draft.certification == rating, {
                                        draft = draft.copy(certification = if (draft.certification == rating) "" else rating)
                                    })
                                }
                            }
                        }
                    }
                }

                FilterSection("Release") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StakTextField(
                            draft.yearFrom, { value -> draft = draft.copy(yearFrom = value.filter(Char::isDigit).take(4)) },
                            "From year", Modifier.weight(1f), height = 44, keyboardType = KeyboardType.Number,
                        )
                        StakTextField(
                            draft.yearTo, { value -> draft = draft.copy(yearTo = value.filter(Char::isDigit).take(4)) },
                            "To year", Modifier.weight(1f), height = 44, keyboardType = KeyboardType.Number,
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        discoverDecades.forEach { (value, label) ->
                            val on = if (value.isEmpty()) draft.yearFrom.isEmpty() && draft.yearTo.isEmpty()
                            else if (value == "1900") draft.yearFrom == "1900" && draft.yearTo == "1979"
                            else draft.yearFrom == value && draft.yearTo == (value.toInt() + 9).toString()
                            SheetChip(label, on, {
                                draft = when {
                                    value.isEmpty() -> draft.copy(yearFrom = "", yearTo = "")
                                    value == "1900" -> draft.copy(yearFrom = "1900", yearTo = "1979")
                                    else -> draft.copy(yearFrom = value, yearTo = (value.toInt() + 9).toString())
                                }
                            })
                        }
                    }
                    ToggleRow("Only released titles", draft.releasedOnly) { draft = draft.copy(releasedOnly = it) }
                }

                FilterSection("Language & country") {
                    StakTextField(languageQuery, { languageQuery = it }, "Find a language", height = 44)
                    DiscoverySelect(
                        "Original language", draft.language,
                        listOf("" to "Any language") + languages,
                        { draft = draft.copy(language = it) },
                    )
                    DiscoverySelect(
                        "Origin country", draft.country,
                        countries,
                        { draft = draft.copy(country = it) },
                    )
                }

                FilterSection("Your library") {
                    ToggleRow("Hide watched", draft.hideWatched) { draft = draft.copy(hideWatched = it) }
                    ToggleRow("Hide library titles", draft.hideLibrary) { draft = draft.copy(hideLibrary = it) }
                    ToggleRow("Hide watchlist titles", draft.hideWatchlist) { draft = draft.copy(hideWatchlist = it) }
                }

                FilterSection("Sort by") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        discoverSorts.forEach { (id, label) ->
                            SheetChip(label, draft.sort == id, { draft = draft.copy(sort = id) })
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            StakHairline()
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (validation != null) Text(validation, fontFamily = TextFont, fontSize = 10.sp, lineHeight = 15.sp, color = StakAccentInk)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StakButton(
                        "Reset",
                        { draft = DiscoverFilters(type = draft.type, sort = draft.sort) },
                        Modifier.weight(1f), compact = true,
                    )
                    StakButton(
                        "Show results",
                        { if (validation == null) onApply(draft) },
                        Modifier.weight(1f), variant = StakButtonVariant.Primary,
                        enabled = validation == null, compact = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.heightIn(min = 40.dp).clip(shape)
            .background(if (selected) StakText else Color.Transparent)
            .border(1.dp, if (selected) StakText else Color.White.copy(alpha = .16f), shape)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label.uppercase(), fontFamily = TextFont, fontSize = 9.5.sp, letterSpacing = .5.sp,
            color = if (selected) StakBackground else StakTextMuted, maxLines = 1,
        )
    }
}

@Composable
private fun FilterSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            title.uppercase(), fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = .9.sp,
            color = StakTextMuted, modifier = Modifier.padding(bottom = 2.dp),
        )
        content()
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontFamily = TextFont, fontSize = 11.5.sp, color = StakText, modifier = Modifier.weight(1f))
        Switch(checked, onChange, modifier = Modifier.semantics { contentDescription = label })
    }
}

@Composable
private fun NumberStepper(value: String, onChange: (String) -> Unit) {
    val number = value.toIntOrNull()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        StepButton("−", enabled = (number ?: 0) > 0) {
            val next = (number ?: 0) - 1
            onChange(if (next <= 0) "" else next.toString())
        }
        Text(
            number?.toString() ?: "Any", fontFamily = TextFont, fontSize = 10.5.sp, color = StakText,
            textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 30.dp),
        )
        StepButton("+", enabled = (number ?: 0) < 30) {
            onChange(((number ?: 0) + 1).toString())
        }
    }
}

@Composable
private fun StepButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.size(38.dp).clip(shape)
            .border(1.dp, Color.White.copy(alpha = if (enabled) .2f else .08f), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontFamily = TextFont, fontSize = 15.sp, color = if (enabled) StakText else StakTextFaint)
    }
}
