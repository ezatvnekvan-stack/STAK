package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import coil.compose.AsyncImage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import app.stak.nativeapp.data.catalog.Acting
import app.stak.nativeapp.data.catalog.PersonCredit
import app.stak.nativeapp.data.catalog.PersonPage
import app.stak.nativeapp.data.catalog.PersonProfile
import app.stak.nativeapp.data.catalog.PersonSummary
import app.stak.nativeapp.data.catalog.SearchIndex
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.net.DirectServices
import app.stak.nativeapp.data.net.text

/** Person page loader; the shared metadata cache answers a repeat visit. */
class PersonViewModel : ViewModel() {
    private val _page = MutableStateFlow<PersonPage?>(null)
    val page: StateFlow<PersonPage?> = _page
    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error
    private var loadedId: String? = null

    fun load(id: String) {
        if (loadedId == id) return
        loadedId = id
        fetch(id)
    }

    fun retry() {
        val id = loadedId ?: return
        loadedId = null
        fetch(id)
    }

    private fun fetch(id: String) {
        viewModelScope.launch {
            _loading.value = true
            _error.value = null
            runCatching { DirectServices.personPage(id) }
                .onSuccess { page ->
                    _page.value = page
                    if (page == null) _error.value = "Could not load this person."
                }
                .onFailure {
                    _error.value = "Could not load this person. Check the TMDb key and the connection."
                }
            _loading.value = false
        }
    }
}

@Composable
fun PersonScreen(
    id: String,
    onBack: () -> Unit,
    onOpenTitle: (MediaItem) -> Unit,
    viewModel: PersonViewModel = viewModel(key = "person:$id")
) {
    val page by viewModel.page.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val error by viewModel.error.collectAsState()
    var role by remember(id) { mutableStateOf("") }
    var newestFirst by remember(id) { mutableStateOf(false) }
    var limit by remember(id) { mutableStateOf(24) }
    var appearancesOpen by remember(id) { mutableStateOf(false) }
    LaunchedEffect(id) { viewModel.load(id) }

    LaunchedEffect(page) {
        val first = page?.roles?.firstOrNull()?.id
        if (first != null && role.isBlank()) role = first
    }

    val selected = page?.creditsByRole?.get(role).orEmpty()
    val sorted = remember(selected, newestFirst) {
        if (newestFirst) selected.sortedByDescending { it.year } else selected
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 120.dp)) {
        item(key = "hero") {
            PersonHero(page?.profile, page, onBack, placeholder = page == null && loading)
        }
        if (error != null) {
            item(key = "error") {
                Box(Modifier.padding(16.dp)) {
                    StakState("Could not load this person", error.orEmpty(), "Retry", onAction = { viewModel.retry() })
                }
            }
        } else if (loading) {
            item(key = "skeleton") { PersonSkeleton() }
        } else if (page != null) {
            val knownFor = page!!.knownFor
            if (knownFor.isNotEmpty()) {
                item(key = "known-for") {
                    Column {
                        SectionLine("KNOWN FOR", "BY POPULARITY")
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(knownFor, key = { "${it.item.type}:${it.item.mediaKey}" }) { credit ->
                                KnownForCard(credit, stakItemMotion()) { onOpenTitle(credit.item) }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
            item(key = "roles") {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Spacer(Modifier.height(10.dp))
                    if (page!!.roles.isNotEmpty()) {
                        StakSegments(
                            page!!.roles.map { it.id to "${it.label} ${it.count}" },
                            role,
                            { role = it; limit = 24 }
                        )
                    }
                }
            }
            item(key = "credit-header") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "FILMOGRAPHY", Modifier.weight(1f), fontFamily = TextFont,
                        fontSize = 9.sp, letterSpacing = 1.2.sp, color = StakTextMuted
                    )
                    Text(
                        if (newestFirst) "NEWEST" else "POPULAR",
                        fontFamily = TextFont, fontSize = 9.sp, letterSpacing = 0.8.sp,
                        color = StakTextMuted, modifier = Modifier.clickable { newestFirst = !newestFirst }.padding(8.dp)
                    )
                }
            }
            if (sorted.isEmpty()) {
                item(key = "empty") {
                    Box(Modifier.padding(16.dp)) {
                        StakState("No credits", "TMDb has no entries in this role for this person.")
                    }
                }
            } else {
                itemsIndexed(sorted.take(limit), key = { _, c -> "${c.item.type}:${c.item.mediaKey}" }) { _, credit ->
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        PersonCreditRow(credit) { onOpenTitle(credit.item) }
                    }
                }
                if (sorted.size > limit) {
                    item(key = "more") {
                        Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            StakButton(
                                "SHOW ${sorted.size - limit} MORE",
                                { limit += 24 }, Modifier.fillMaxWidth(), variant = StakButtonVariant.Ghost
                            )
                        }
                    }
                }
            }
            val appearances = page!!.appearances
            if (appearances.isNotEmpty()) {
                item(key = "appearances-toggle") {
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Row(
                            Modifier.fillMaxWidth()
                                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                                .clickable { appearancesOpen = !appearancesOpen }
                                .padding(vertical = 11.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (appearancesOpen) "HIDE APPEARANCES"
                                else "APPEARANCES · ${appearances.size}",
                                fontFamily = TextFont, fontSize = 9.sp,
                                letterSpacing = 1.sp, color = StakTextMuted
                            )
                        }
                    }
                }
                if (appearancesOpen) {
                    itemsIndexed(appearances, key = { _, c -> "a:${c.item.type}:${c.item.mediaKey}" }) { _, credit ->
                        Column(Modifier.padding(horizontal = 16.dp)) {
                            PersonCreditRow(credit, muted = true) { onOpenTitle(credit.item) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonHero(profile: PersonProfile?, page: PersonPage?, onBack: () -> Unit, placeholder: Boolean = false) {
    val credits = page?.creditsByRole?.values?.flatten().orEmpty()
    val films = credits.count { it.item.type != "series" }
    val series = credits.count { it.item.type == "series" }
    val dates = when {
        profile?.birthday.isNullOrBlank() -> null
        profile.deathday.isNullOrBlank() -> profile.birthday.take(4)
        else -> "${profile.birthday.take(4)}–${profile.deathday.take(4)}"
    }
    val facts = listOfNotNull(
        profile?.department?.uppercase()?.takeIf { it.isNotBlank() },
        dates,
        profile?.placeOfBirth?.substringAfterLast(",")?.trim()?.uppercase()?.takeIf { it.isNotBlank() },
        if (films > 0) "$films FILMS" else null,
        if (series > 0) "$series SERIES" else null
    ).joinToString(" · ")

    Box(Modifier.fillMaxWidth().height(300.dp)) {
        if (profile?.profile != null) {
            AsyncImage(
                model = profile.profile, contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                Modifier.fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF1C1D20), Color(0xFF0C0C0D))))
            )
            if (!placeholder) {
                Text(
                    (profile?.name?.take(1) ?: "?").uppercase(),
                    fontFamily = DisplayFont, fontSize = 80.sp, color = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0.42f to Color.Transparent,
                    0.78f to StakBackground.copy(alpha = 0.72f),
                    1f to StakBackground
                )
            )
        )
        Row(
            Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 12.dp)
                .size(36.dp)
                .clip(CircleShape)
                .background(StakBackground.copy(alpha = 0.55f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                .clickable(onClick = onBack),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Lucide.ChevronRight, "Back", tint = StakText,
                modifier = Modifier.size(17.dp).graphicsLayer { rotationZ = 180f }
            )
        }
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                profile?.name.orEmpty().uppercase(),
                fontFamily = DisplayFont, fontSize = 24.sp, lineHeight = 27.sp,
                letterSpacing = 2.sp, color = StakText,
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            if (facts.isNotBlank()) {
                Spacer(Modifier.height(7.dp))
                Text(
                    facts, fontFamily = TextFont, fontSize = 9.sp, lineHeight = 14.sp,
                    letterSpacing = 0.5.sp, color = StakTextMuted
                )
            }
        }
    }
}

@Composable
private fun SectionLine(title: String, right: String? = null) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title, Modifier.weight(1f), fontFamily = TextFont, fontSize = 9.sp,
            letterSpacing = 1.2.sp, color = StakTextMuted
        )
        if (right != null) {
            Text(right, fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = 0.6.sp, color = StakTextFaint)
        }
    }
}

@Composable
private fun KnownForCard(credit: PersonCredit, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val press = rememberPressMotion()
    Column(modifier.width(78.dp).pressMotion(press).clickable(interactionSource = press.source, indication = androidx.compose.foundation.LocalIndication.current, onClick = onClick)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(3.dp))
                .background(StakSurface)
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(3.dp))
        ) {
            if (!credit.item.poster.isNullOrBlank()) {
                AsyncImage(
                    model = credit.item.poster, contentDescription = null,
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            credit.item.name, fontFamily = TextFont, fontSize = 8.5.sp, lineHeight = 11.sp,
            color = StakTextMuted, maxLines = 2, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PersonCreditRow(credit: PersonCredit, muted: Boolean = false, onClick: () -> Unit) {
    val inLibrary = remember(credit.item.mediaKey) { SearchIndex.inLibrary(credit.item) }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(
            Modifier.width(34.dp).aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(3.dp))
                .background(StakSurface)
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(3.dp))
                .graphicsLayer { if (muted) alpha = 0.6f }
        ) {
            if (!credit.item.poster.isNullOrBlank()) {
                AsyncImage(
                    model = credit.item.poster, contentDescription = null,
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                credit.item.name, fontFamily = TextFont, fontSize = 11.5.sp,
                color = if (muted) StakTextMuted else StakText,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                creditMeta(credit), fontFamily = TextFont, fontSize = 9.sp,
                color = StakTextFaint, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (inLibrary) {
            Box(Modifier.size(4.dp).background(StakAccent, CircleShape))
        }
    }
    StakHairline()
}

private fun creditMeta(credit: PersonCredit): String {
    val role = when (credit.department) {
        Acting -> credit.character?.takeIf { it.isNotBlank() }?.let { "as $it" } ?: "Actor"
        else -> credit.roles.joinToString(" · ").ifBlank { "Crew" }
    }
    return listOfNotNull(credit.year.takeIf { it.isNotBlank() }, role).joinToString(" · ")
}

@Composable
private fun PersonSkeleton() {
    Column(Modifier.padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(4) { ShimmerBox(Modifier.width(78.dp).aspectRatio(2f / 3f), corner = 3) }
        }
        Spacer(Modifier.height(18.dp))
        repeat(5) {
            Row(Modifier.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                ShimmerBox(Modifier.width(34.dp).aspectRatio(2f / 3f), corner = 3)
                Spacer(Modifier.width(11.dp))
                Column {
                    ShimmerBox(Modifier.fillMaxWidth(0.55f).height(11.dp), corner = 2)
                    Spacer(Modifier.height(6.dp))
                    ShimmerBox(Modifier.fillMaxWidth(0.32f).height(9.dp), corner = 2)
                }
            }
        }
    }
}

/** PEOPLE tab rows: portrait, name, role and the two titles people know them from. */
@Composable
internal fun SearchPeopleRows(people: List<PersonSummary>, onOpen: (PersonSummary) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        people.forEach { person ->
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(person) }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    Modifier.size(46.dp).clip(CircleShape).background(StakSurface)
                        .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (person.profile != null) {
                        AsyncImage(
                            model = person.profile, contentDescription = null,
                            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            person.name.take(1).uppercase(), fontFamily = DisplayFont,
                            fontSize = 18.sp, color = StakTextFaint
                        )
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        person.name, fontFamily = TextFont, fontSize = 12.5.sp,
                        color = StakText, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        listOfNotNull(person.department.uppercase(), person.knownFor.takeIf { it.isNotBlank() })
                            .joinToString(" · "),
                        fontFamily = TextFont, fontSize = 9.sp, color = StakTextMuted,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(Lucide.ChevronRight, null, tint = StakTextFaint, modifier = Modifier.size(14.dp))
            }
            StakHairline()
        }
    }
}
