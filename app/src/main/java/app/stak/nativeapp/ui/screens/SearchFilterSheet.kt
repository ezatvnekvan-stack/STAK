package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.catalog.DiscoveryFilters
import app.stak.nativeapp.data.catalog.DiscoveryOption
import app.stak.nativeapp.data.catalog.ImdbRating
import app.stak.nativeapp.data.net.text
import app.stak.nativeapp.data.net.number

@Composable
fun SearchFilterSheet(value: DiscoveryFilters, genres: List<DiscoveryOption>, onDismiss: () -> Unit, onApply: (DiscoveryFilters) -> Unit) {
    var draft by remember { mutableStateOf(value) }
    val year = java.time.LocalDate.now().year
    val validation = draft.validationError()
    val yearPresets = listOf(
        Triple("This year", year, year),
        Triple("2020s", 2020, year),
        Triple("2010s", 2010, 2019),
        Triple("2000s", 2000, 2009),
        Triple("90s", 1990, 1999),
        Triple("Older", 1900, 1989)
    )
    val yearValue = yearPresets.firstOrNull { it.second.toString() == draft.yearFrom && it.third.toString() == draft.yearTo }?.first ?: "Custom"
    PopupCard(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Filters", Modifier.weight(1f), fontFamily = DotoFont, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = StakText)
                StakIconButton(onDismiss) { Icon(Lucide.X, "Close filters", tint = StakText, modifier = Modifier.size(18.dp)) }
            }
            Column(Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                StakChoiceRow(
                    "Sort", draft.sort,
                    listOf("" to "Popular", "primary_release_date.desc" to "Newest", "primary_release_date.asc" to "Oldest", "original_title.asc" to "A–Z")
                ) { draft = draft.copy(sort = it) }
                StakChoiceRow(
                    "Genre", draft.genre,
                    listOf("" to "Any") + genres.distinctBy { it.name }.map { it.id to it.name }
                ) { draft = draft.copy(genre = it) }
                StakChoiceRow(
                    "Year", yearValue,
                    yearPresets.map { (label, from, to) -> "$label" to label }
                ) { label ->
                    yearPresets.firstOrNull { it.first == label }?.let { (_, from, to) ->
                        draft = draft.copy(yearFrom = from.toString(), yearTo = to.toString())
                    }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StakTextField(draft.yearFrom, { draft = draft.copy(yearFrom = it) }, "From", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Number)
                    StakTextField(draft.yearTo, { draft = draft.copy(yearTo = it) }, "To", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Number)
                }
                StakChoiceRow(
                    "Min IMDb rating", draft.imdbRating,
                    listOf("" to "Any", "6" to "6+", "7" to "7+", "8" to "8+", "9" to "9+")
                ) { draft = draft.copy(imdbRating = it) }
                if (validation != null) Text(
                    validation, fontFamily = SpaceMonoFont, fontSize = 10.5.sp, lineHeight = 16.sp,
                    color = StakAccentInk, modifier = Modifier.padding(vertical = 10.dp)
                )
            }
            PopupDivider()
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StakButton("Reset", { draft = DiscoveryFilters() }, Modifier.weight(1f), compact = true)
                StakButton("Show results", { onApply(draft) }, Modifier.weight(1f), variant = StakButtonVariant.Primary, enabled = validation == null, compact = true)
            }
        }
    }
}
