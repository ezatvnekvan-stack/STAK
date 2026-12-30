package app.stak.nativeapp.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.platform.LocalDensity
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
import app.stak.nativeapp.data.catalog.PersonStats
import app.stak.nativeapp.data.catalog.PersonSummary
import app.stak.nativeapp.data.catalog.filterPersonCredits
import app.stak.nativeapp.data.catalog.personYearGroups
import app.stak.nativeapp.data.catalog.sortedPersonCredits
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.net.DirectServices
import java.time.LocalDate
import java.time.Period

private val PersonHeroHeight = 380.dp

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

/**
 * The person page is an editorial overview: a collapsing portrait hero, the facts that explain who
 * this person is, a career snapshot, what they are known for, and a filmography that can be sliced
 * by department, media type and order. Writers and directors get exactly the same page as actors;
 * the hero eyebrow, the known-for captions and the row meta read from the credit's department.
 */
@Composable
fun PersonScreen(
    id: String,
    onBack: () -> Unit,
    onOpenTitle: (MediaItem) -> Unit,
    viewModel: PersonViewModel = viewModel(key = "person:$id"),
) {
    val page by viewModel.page.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val error by viewModel.error.collectAsState()
    var role by remember(id) { mutableStateOf("") }
    var typeFilter by remember(id) { mutableStateOf("all") }
    var newestFirst by remember(id) { mutableStateOf(false) }
    var limit by remember(id) { mutableStateOf(24) }
    var biographyOpen by remember(id) { mutableStateOf(false) }
    var appearancesOpen by remember(id) { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val reduced = LocalReducedMotion.current
    LaunchedEffect(id) { viewModel.load(id) }

    val data = page
    LaunchedEffect(data?.profile?.id) {
        val first = data?.roles?.firstOrNull()?.id
        if (first != null && data?.creditsByRole?.get(role) == null) role = first
    }
    LaunchedEffect(role, typeFilter, newestFirst) { limit = 24 }

    val heroPx = with(LocalDensity.current) { PersonHeroHeight.toPx() }
    val scrolled by remember(heroPx) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > heroPx * 0.55f
        }
    }
    val barAlpha by animateFloatAsState(
        if (scrolled) 1f else 0f,
        tween(if (reduced) 0 else StakMotion.Quick),
        label = "person-bar"
    )

    val selected = data?.creditsByRole?.get(role).orEmpty()
    val movies = remember(selected) { selected.count { it.item.type != "series" } }
    val series = remember(selected) { selected.count { it.item.type == "series" } }
    LaunchedEffect(role, movies, series) {
        // A media type the newly selected role does not have must not keep the list empty.
        if (typeFilter == "movie" && movies == 0) typeFilter = "all"
        if (typeFilter == "series" && series == 0) typeFilter = "all"
    }
    val byType = remember(selected, typeFilter) { filterPersonCredits(selected, typeFilter) }
    val sorted = remember(byType, newestFirst) { sortedPersonCredits(byType, newestFirst) }
    val shown = remember(sorted, limit) { sorted.take(limit) }
    val groups = remember(shown, newestFirst) { if (newestFirst) personYearGroups(shown) else emptyList() }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(bottom = 120.dp),
        ) {
            item(key = "hero") {
                PersonHero(data, listState, heroPx, typeFilter) { typeFilter = if (typeFilter == it) "all" else it }
            }
            if (error != null && data == null) {
                item(key = "error") {
                    Box(Modifier.padding(16.dp)) {
                        StakState("Could not load this person", error.orEmpty(), "Retry", onAction = { viewModel.retry() })
                    }
                }
            } else if (data == null) {
                item(key = "skeleton") { PersonSkeleton() }
            } else {
                item(key = "about") {
                    AboutBlock(data, biographyOpen, { biographyOpen = !biographyOpen })
                }
                if (data.stats.credits > 0) item(key = "career") { CareerBlock(data.stats) }
                if (data.knownFor.isNotEmpty()) {
                    item(key = "known") { KnownForRail(data.knownFor, onOpenTitle) }
                }
                item(key = "filters") {
                    PersonFilters(
                        roles = data.roles,
                        role = role,
                        onRole = { role = it },
                        typeFilter = typeFilter,
                        onType = { typeFilter = it },
                        all = selected.size,
                        movies = movies,
                        series = series,
                        newestFirst = newestFirst,
                        onSort = { newestFirst = !newestFirst },
                    )
                }
                if (shown.isEmpty()) {
                    item(key = "empty") {
                        Box(Modifier.padding(16.dp)) {
                            StakState(
                                "No titles here",
                                if (typeFilter == "all") "TMDb has no entries in this role." else "No ${if (typeFilter == "movie") "film" else "series"} credits in this role.",
                                "Show all titles",
                                onAction = { typeFilter = "all" },
                            )
                        }
                    }
                } else if (newestFirst) {
                    groups.forEach { (year, rows) ->
                        item(key = "year:$year") { YearHeader(year, rows.size) }
                        items(rows, key = { "c:${it.item.type}:${it.item.mediaKey}" }) { credit ->
                            CreditRowItem(credit) { onOpenTitle(credit.item) }
                        }
                    }
                } else {
                    itemsIndexed(shown, key = { _, c -> "c:${c.item.type}:${c.item.mediaKey}" }) { index, credit ->
                        CreditRowItem(credit, number = (index + 1).toString().padStart(2, '0')) {
                            onOpenTitle(credit.item)
                        }
                    }
                }
                if (sorted.size > limit) {
                    item(key = "more") {
                        Box(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            StakButton(
                                "SHOW ${sorted.size - limit} MORE",
                                { limit += 24 },
                                Modifier.fillMaxWidth(),
                                variant = StakButtonVariant.Ghost,
                            )
                        }
                    }
                }
                if (data.appearances.isNotEmpty()) {
                    item(key = "appearances") {
                        AppearancesBlock(data.appearances, appearancesOpen, { appearancesOpen = !appearancesOpen }, onOpenTitle)
                    }
                }
            }
        }
        PersonTopBar(data?.profile?.name, barAlpha, onBack)
    }
}

@Composable
private fun PersonTopBar(name: String?, alpha: Float, onBack: () -> Unit) {
    val reduced = LocalReducedMotion.current
    Column(Modifier.fillMaxWidth().background(StakBackground.copy(alpha = alpha * 0.94f))) {
        Spacer(Modifier.height(safeTopInset(8.dp)))
        Row(
            Modifier.fillMaxWidth().height(42.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(36.dp).clip(CircleShape)
                    .background(StakBackground.copy(alpha = 0.55f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Lucide.ChevronRight, "Back", tint = StakText,
                    modifier = Modifier.size(17.dp).graphicsLayer { rotationZ = 180f },
                )
            }
            Spacer(Modifier.width(10.dp))
            AnimatedVisibility(
                visible = alpha > 0.5f,
                enter = if (reduced) androidx.compose.animation.EnterTransition.None else fadeIn(tween(StakMotion.Quick)),
                exit = if (reduced) androidx.compose.animation.ExitTransition.None else fadeOut(tween(StakMotion.Quick)),
            ) {
                Text(
                    name.orEmpty().uppercase(), fontFamily = DisplayFont, fontSize = 12.sp,
                    letterSpacing = 1.2.sp, color = StakText, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PersonHero(page: PersonPage?, listState: LazyListState, heroPx: Float, typeFilter: String, onTypeChip: (String) -> Unit) {
    val profile = page?.profile
    val stats = page?.stats
    val eyebrow = page?.roles?.take(2)?.joinToString(" · ") { it.label }.orEmpty()
    Box(Modifier.fillMaxWidth().height(PersonHeroHeight)) {
        if (profile?.profile != null) {
            AsyncImage(
                model = profile.profile, contentDescription = null,
                contentScale = ContentScale.Crop, alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    translationY = if (listState.firstVisibleItemIndex == 0) {
                        listState.firstVisibleItemScrollOffset * 0.30f
                    } else 0f
                },
            )
        } else {
            Box(
                Modifier.fillMaxSize()
                    .background(Brush.verticalGradient(listOf(StakSurface3, StakBackgroundAlt)))
            )
            if (page != null) {
                Text(
                    page.profile.name.take(1).uppercase(), fontFamily = DisplayFont, fontSize = 96.sp,
                    color = Color.White.copy(alpha = 0.14f), modifier = Modifier.align(Alignment.Center),
                )
            }
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0.36f to Color.Transparent,
                    0.74f to StakBackground.copy(alpha = 0.72f),
                    1f to StakBackground,
                )
            )
        )
        Column(
            Modifier.align(Alignment.BottomStart).padding(horizontal = 16.dp, vertical = 14.dp)
                .graphicsLayer {
                    alpha = if (listState.firstVisibleItemIndex == 0) {
                        (1f - listState.firstVisibleItemScrollOffset / (heroPx * 0.95f)).coerceIn(0f, 1f)
                    } else 0f
                }
        ) {
            if (eyebrow.isNotBlank()) {
                Text(eyebrow, fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = 1.6.sp, color = StakTextMuted)
                Spacer(Modifier.height(7.dp))
            }
            Text(
                profile?.name.orEmpty().uppercase(), fontFamily = DisplayFont,
                fontSize = 29.sp, lineHeight = 31.sp, color = StakText,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            val facts = personHeroFacts(profile)
            if (facts.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(facts, fontFamily = TextFont, fontSize = 9.sp, lineHeight = 14.sp, letterSpacing = 0.4.sp, color = StakTextMuted)
            }
            if (stats != null && (stats.films > 0 || stats.series > 0)) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (stats.films > 0) HeroChip("${stats.films} FILMS", typeFilter == "movie") { onTypeChip("movie") }
                    if (stats.series > 0) HeroChip("${stats.series} SERIES", typeFilter == "series") { onTypeChip("series") }
                }
            }
        }
    }
}

@Composable
private fun HeroChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label, fontFamily = TextFont, fontSize = 8.sp, letterSpacing = 1.sp,
        color = if (selected) StakAccentInk else StakTextMuted,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, if (selected) StakAccent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
    )
}

@Composable
private fun AboutBlock(page: PersonPage, biographyOpen: Boolean, onToggleBiography: () -> Unit) {
    val profile = page.profile
    val reduced = LocalReducedMotion.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        SearchLabel(
            "ABOUT",
            if (!profile.biography.isNullOrBlank()) if (biographyOpen) "LESS" else "MORE" else null,
            number = 1,
        ) { onToggleBiography() }
        if (!profile.biography.isNullOrBlank()) {
            Text(
                profile.biography.orEmpty(),
                fontFamily = TextFont, fontSize = 10.5.sp, lineHeight = 17.sp, color = StakTextMuted,
                maxLines = if (biographyOpen) 60 else 4, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.animateContentSize(tween(if (reduced) 0 else StakMotion.Standard)),
            )
            Spacer(Modifier.height(8.dp))
        }
        personBirthFacts(profile)?.let { PersonFact("BORN", it) }
        profile.deathday?.let { died -> PersonFact("DIED", formatDay(died) ?: died.replace('-', '.')) }
        if (profile.alsoKnownAs.isNotEmpty()) PersonFact("ALSO KNOWN AS", profile.alsoKnownAs.joinToString(" · "))
        PersonFact("KNOWN FOR", departmentLabel(profile.department))
    }
}

@Composable
private fun PersonFact(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
        Text(
            label, Modifier.width(96.dp), fontFamily = TextFont, fontSize = 8.sp,
            letterSpacing = 1.sp, color = StakTextFaint,
        )
        Text(value, Modifier.weight(1f), fontFamily = TextFont, fontSize = 9.5.sp, lineHeight = 14.sp, color = StakTextMuted)
    }
}

@Composable
private fun CareerBlock(stats: PersonStats) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        SearchLabel("CAREER", stats.firstYear?.let { "SINCE $it" }, number = 2)
        if (stats.decades.size >= 2) {
            val max = stats.decades.maxOf { it.second }.coerceAtLeast(1)
            Row(
                Modifier.fillMaxWidth().height(58.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                stats.decades.forEach { (label, count) ->
                    Column(
                        Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.Bottom,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.fillMaxWidth().height((38f * count / max).dp)
                                .background(if (count == max) StakAccent else Color.White.copy(alpha = 0.18f))
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(label, fontFamily = TextFont, fontSize = 7.sp, letterSpacing = 0.4.sp, color = StakTextFaint, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            if (stats.leadRoles > 0) CareerStat("LEAD ROLES", stats.leadRoles.toString())
            stats.busiestYear?.let { CareerStat("BUSIEST", "$it · ${stats.busiestCount} ${if (stats.busiestCount == 1) "TITLE" else "TITLES"}") }
            if (stats.firstYear != null && stats.lastYear != null && stats.firstYear != stats.lastYear) {
                CareerStat("ACTIVE", "${stats.firstYear}–${stats.lastYear}")
            }
        }
    }
}

@Composable
private fun CareerStat(label: String, value: String) {
    Column {
        Text(label, fontFamily = TextFont, fontSize = 7.sp, letterSpacing = 1.sp, color = StakTextFaint)
        Spacer(Modifier.height(3.dp))
        Text(value, fontFamily = TextFont, fontSize = 10.sp, color = StakText)
    }
}

@Composable
private fun KnownForRail(knownFor: List<PersonCredit>, onOpenTitle: (MediaItem) -> Unit) {
    Column {
        Box(Modifier.padding(horizontal = 16.dp)) { SearchLabel("KNOWN FOR", "BY POPULARITY", number = 3) }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(knownFor, key = { "${it.item.type}:${it.item.mediaKey}" }) { credit ->
                KnownForCard(credit, stakItemMotion()) { onOpenTitle(credit.item) }
            }
        }
    }
}

@Composable
private fun KnownForCard(credit: PersonCredit, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val press = rememberPressMotion()
    Column(
        modifier.width(108.dp).pressMotion(press)
            .clickable(interactionSource = press.source, indication = androidx.compose.foundation.LocalIndication.current, onClick = onClick)
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(3.dp)).background(StakSurface)
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(3.dp))
        ) {
            if (!credit.item.poster.isNullOrBlank()) {
                TintedStakArtwork(
                    model = credit.item.poster, contentDescription = null,
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            credit.item.name, fontFamily = TextFont, fontSize = 10.sp, lineHeight = 13.sp,
            color = StakText, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            creditRoleLine(credit, withEpisodes = false), fontFamily = TextFont, fontSize = 8.sp,
            color = StakTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PersonFilters(
    roles: List<app.stak.nativeapp.data.catalog.PersonRole>,
    role: String,
    onRole: (String) -> Unit,
    typeFilter: String,
    onType: (String) -> Unit,
    all: Int,
    movies: Int,
    series: Int,
    newestFirst: Boolean,
    onSort: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))
        if (roles.isNotEmpty()) {
            StakSegments(roles.map { it.id to "${it.label} ${it.count}" }, role, onRole)
            Spacer(Modifier.height(8.dp))
        }
        val types = buildList {
            add("all" to "ALL $all")
            if (movies > 0) add("movie" to "MOVIES $movies")
            if (series > 0) add("series" to "SERIES $series")
        }
        if (types.size > 1) {
            StakSegments(types, if (types.any { it.first == typeFilter }) typeFilter else "all", onType)
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("04", fontFamily = TextFont, fontSize = 8.sp, letterSpacing = .8.sp, color = StakTextMuted)
            Spacer(Modifier.width(7.dp))
            Box(Modifier.width(14.dp).height(1.dp).background(Color.White.copy(alpha = .22f)))
            Spacer(Modifier.width(9.dp))
            Text("FILMOGRAPHY", Modifier.weight(1f), fontFamily = TextFont, fontSize = 9.sp, letterSpacing = 1.3.sp, color = StakTextMuted)
            Text(
                "POPULAR", fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = 1.sp,
                color = if (!newestFirst) StakText else StakTextMuted,
                modifier = Modifier.clickable(enabled = newestFirst, onClick = onSort).padding(6.dp),
            )
            Text(
                "NEWEST", fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = 1.sp,
                color = if (newestFirst) StakText else StakTextMuted,
                modifier = Modifier.clickable(enabled = !newestFirst, onClick = onSort).padding(6.dp),
            )
        }
    }
}

@Composable
private fun YearHeader(year: String, count: Int) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(year, fontFamily = DisplayFont, fontSize = 15.sp, letterSpacing = 1.sp, color = StakText)
        Spacer(Modifier.weight(1f))
        Text("$count ${if (count == 1) "TITLE" else "TITLES"}", fontFamily = TextFont, fontSize = 8.sp, letterSpacing = 0.8.sp, color = StakTextFaint)
    }
}

@Composable
private fun CreditRowItem(credit: PersonCredit, number: String? = null, onClick: () -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            if (number != null) {
                Text(number, Modifier.width(16.dp), fontFamily = TextFont, fontSize = 8.sp, color = StakTextFaint)
            }
            Box(
                Modifier.width(44.dp).aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(3.dp)).background(StakSurface)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(3.dp))
            ) {
                if (!credit.item.poster.isNullOrBlank()) {
                    AsyncImage(
                        model = credit.item.poster, contentDescription = null,
                        contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    credit.item.name, fontFamily = TextFont, fontSize = 11.5.sp, color = StakText,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    creditMetaLine(credit), fontFamily = TextFont, fontSize = 9.sp,
                    color = StakTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Lucide.ChevronRight, null, tint = StakTextFaint, modifier = Modifier.size(14.dp))
        }
        StakHairline()
    }
}

@Composable
private fun AppearancesBlock(
    appearances: List<PersonCredit>,
    open: Boolean,
    onToggle: () -> Unit,
    onOpenTitle: (MediaItem) -> Unit,
) {
    val reduced = LocalReducedMotion.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(16.dp))
        Row(
            Modifier.fillMaxWidth()
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                .clickable(onClick = onToggle)
                .padding(vertical = 11.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (open) "HIDE APPEARANCES" else "APPEARANCES · ${appearances.size}",
                fontFamily = TextFont, fontSize = 9.sp, letterSpacing = 1.sp, color = StakTextMuted,
            )
        }
        AnimatedVisibility(
            visible = open,
            enter = if (reduced) androidx.compose.animation.EnterTransition.None else fadeIn(tween(StakMotion.Quick)) + expandVertically(tween(StakMotion.Standard)),
            exit = if (reduced) androidx.compose.animation.ExitTransition.None else fadeOut(tween(StakMotion.Quick)) + shrinkVertically(tween(StakMotion.Standard)),
        ) {
            Column {
                Spacer(Modifier.height(8.dp))
                appearances.forEach { credit ->
                    CreditRowItem(credit) { onOpenTitle(credit.item) }
                }
            }
        }
    }
}

private fun creditMetaLine(credit: PersonCredit): String {
    val role = creditRoleLine(credit, withEpisodes = true)
    return listOfNotNull(credit.year.takeIf { it.isNotBlank() }, role).joinToString(" · ")
}

private fun creditRoleLine(credit: PersonCredit, withEpisodes: Boolean): String {
    val base = when (credit.department) {
        Acting -> credit.character?.takeIf { it.isNotBlank() }?.let { "as $it" } ?: "Actor"
        else -> credit.roles.joinToString(" · ").ifBlank { departmentLabel(credit.department) }
    }
    return if (withEpisodes && credit.episodes != null) "$base · ${credit.episodes} eps" else base
}

private fun departmentLabel(department: String): String = department.lowercase().replaceFirstChar { it.uppercase() }

private fun personHeroFacts(profile: PersonProfile?): String {
    if (profile == null) return ""
    val birthYear = profile.birthday?.take(4)?.takeIf { it.toIntOrNull() != null }
    val deathYear = profile.deathday?.take(4)?.takeIf { it.toIntOrNull() != null }
    val dates = when {
        birthYear == null -> null
        deathYear != null -> "$birthYear–$deathYear"
        else -> birthYear
    }
    val age = personAge(profile)
    val place = profile.placeOfBirth?.substringAfterLast(",")?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
    return listOfNotNull(dates, age, place).joinToString(" · ")
}

private fun personBirthFacts(profile: PersonProfile): String? {
    val day = formatDay(profile.birthday) ?: return null
    val place = profile.placeOfBirth?.trim()?.takeIf { it.isNotBlank() }
    return listOfNotNull(day, place).joinToString(" · ")
}

private fun personAge(profile: PersonProfile): String? {
    val birth = parseDate(profile.birthday) ?: return null
    val end = parseDate(profile.deathday) ?: LocalDate.now()
    val years = runCatching { Period.between(birth, end).years }.getOrNull() ?: return null
    return years.takeIf { it in 0..130 }?.let { "$it" }
}

/** "1996-01-03" -> "3 January 1996". */
private fun formatDay(value: String?): String? {
    val date = parseDate(value) ?: return null
    return "${date.dayOfMonth} ${date.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${date.year}"
}

private fun parseDate(value: String?): LocalDate? =
    value?.takeIf { it.length >= 10 }?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }

@Composable
private fun PersonSkeleton() {
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().height(150.dp)
                .background(Brush.verticalGradient(listOf(StakSurface3, StakBackgroundAlt)))
        )
        Column(Modifier.padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) { ShimmerBox(Modifier.width(108.dp).aspectRatio(2f / 3f), corner = 3) }
            }
            Spacer(Modifier.height(20.dp))
            repeat(6) {
                Row(Modifier.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    ShimmerBox(Modifier.width(44.dp).aspectRatio(2f / 3f), corner = 3)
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
