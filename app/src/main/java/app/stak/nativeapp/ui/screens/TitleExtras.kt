@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import app.stak.nativeapp.data.catalog.MediaRepository
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.net.DirectServices
import app.stak.nativeapp.data.net.text
import app.stak.nativeapp.data.TitleDetails
import app.stak.nativeapp.data.TitlePerson

@Composable private fun ExtrasHeading(text: String) { Text(text.uppercase(), fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, letterSpacing = .3.sp, color = StakText); Spacer(Modifier.height(12.dp)) }

@Composable fun TitleScoreRow(details:TitleDetails?,loading:Boolean=false){
    if(details==null)return
    if(details.imdbRating==null&&details.tomatoes==null&&details.metacritic==null&&details.letterboxd==null){
        // Unknown is not the same as unavailable: while the critic scores are still
        // on their way the slot shows a quiet placeholder instead of a false negative.
        Text(if(loading)"···" else "Ratings unavailable",fontFamily=TextFont,fontSize=11.sp,color=if(loading)StakTextFaint else StakTextMuted)
        return
    }
    TitleRatingRow(details)
}

@Composable fun TitleExtras(details: TitleDetails?, media: MediaItem, onOpenTitle: (MediaItem) -> Unit) {
    var selectedImage by remember(media.mediaKey) { mutableStateOf<String?>(null) }
    var person by remember(media.mediaKey) { mutableStateOf<TitlePerson?>(null) }
    var allCredits by remember(media.mediaKey) { mutableStateOf(false) }
    var allCast by remember(media.mediaKey) { mutableStateOf(false) }
    val gallery = (details?.gallery.orEmpty().ifEmpty { listOfNotNull(media.background, media.poster) }).distinct()
    val cast = details?.cast.orEmpty()
    val crew = details?.crew.orEmpty()
    Column(Modifier.fillMaxWidth().padding(horizontal=16.dp)){
        if(cast.isNotEmpty()){
            Spacer(Modifier.height(24.dp))
            ExtrasHeadingRow("Cast","All cast",onAction={allCast=true})
            LazyRow(horizontalArrangement=Arrangement.spacedBy(10.dp)){
                items(cast,key={"${it.id}:${it.role}"},contentType={"cast"}){actor->
                    CastCard(actor){person=actor}
                }
            }
        }
        if(crew.isNotEmpty()){
            Spacer(Modifier.height(24.dp))
            ExtrasHeadingRow("Crew","All credits",onAction={allCredits=true})
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                crewGroups(crew,media.isSeries).forEach{group->
                    CrewChip(group){group.people.firstOrNull()?.let{person=it}}
                }
            }
        }
        if(gallery.isNotEmpty()){
            Spacer(Modifier.height(24.dp))
            ExtrasHeadingRow("Gallery","${gallery.size} photos",null)
            GalleryMosaic(gallery){selectedImage=it}
        }
        listOf("Collection" to details?.collection.orEmpty(),"Similar titles" to details?.related.orEmpty()).forEach{(heading,titles)->if(titles.isNotEmpty()){
            Spacer(Modifier.height(24.dp));ExtrasHeadingRow(heading,null,null)
            BoxWithConstraints{val width=(maxWidth-24.dp)/3;LazyRow(horizontalArrangement=Arrangement.spacedBy(12.dp)){
                items(titles,key={"${it.type}:${it.id}"},contentType={"related"}){item->StakPosterCard(item,{onOpenTitle(item)},Modifier.width(width))}
            }}
        }}
    }
    if(allCast)GlassAlertDialog({allCast=false},title={Text("Cast",fontFamily=DisplayFont)},text={Column(Modifier.fillMaxWidth().heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
        if(cast.isEmpty())Text("No cast information returned by the provider.",fontFamily=TextFont,fontSize=12.sp,color=StakTextMuted)
        cast.forEach{actor->Row(Modifier.fillMaxWidth().heightIn(min=44.dp).clickable{allCast=false;person=actor},verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            Text(actor.name,Modifier.weight(1f),fontFamily=TextFont,fontSize=12.sp,color=StakText,maxLines=2,overflow=TextOverflow.Ellipsis)
            Text(actor.role,Modifier.weight(.8f),fontFamily=TextFont,fontSize=11.sp,color=StakTextMuted,maxLines=2,overflow=TextOverflow.Ellipsis)
        }}
    }},confirmButton={StakButton("Close",{allCast=false})})
    if(allCredits)GlassAlertDialog({allCredits=false},title={Text("All credits",fontFamily=DisplayFont)},text={Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
        details?.crew.orEmpty().forEach{credit->Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable{allCredits=false;person=credit},verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            Text(credit.name,Modifier.weight(1f),fontFamily=TextFont,fontSize=12.sp,color=StakText)
            Text(credit.role,Modifier.weight(.7f),fontFamily=TextFont,fontSize=11.sp,color=StakTextMuted)
        }}
    }},confirmButton={StakButton("Close",{allCredits=false})})
    selectedImage?.let { picture -> Dialog(onDismissRequest = { selectedImage = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        SmoothDialogWindow()
        Box(Modifier.fillMaxSize().background(Color(0xF2080808))) {
            AsyncImage(picture, "${media.name} artwork", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(16.dp))
            StakButton("Close artwork", { selectedImage = null }, modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp))
        }
    } }
    person?.let { p -> PersonSheet(p, onDismiss = { person = null }, onOpenTitle = { person = null; onOpenTitle(it) }) }
}

@Composable internal fun ExtrasHeadingRow(title:String, action:String?, onAction:(()->Unit)?, number:Int?=null){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        if(number!=null){
            Text(number.toString().padStart(2,'0'),fontFamily=TextFont,fontSize=9.sp,letterSpacing=.8.sp,color=StakTextMuted)
            Spacer(Modifier.width(7.dp))
            Box(Modifier.width(14.dp).height(1.dp).background(Color.White.copy(alpha=.22f)))
            Spacer(Modifier.width(9.dp))
        }
        Text(title.uppercase(),fontFamily=DisplayFont,fontWeight=FontWeight.ExtraBold,fontSize=14.sp,letterSpacing=1.4.sp,color=StakText)
        if(action!=null){
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.heightIn(min=32.dp).clip(RoundedCornerShape(8.dp))
                    .then(if(onAction!=null)Modifier.clickable(role=androidx.compose.ui.semantics.Role.Button){onAction()}else Modifier)
                    .padding(horizontal=4.dp),
                verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.spacedBy(4.dp)
            ){
                Text(action.uppercase(),fontFamily=TextFont,fontSize=9.sp,letterSpacing=.8.sp,color=StakTextMuted,maxLines=1)
                if(onAction!=null)Icon(Lucide.ChevronRight,null,tint=StakTextMuted,modifier=Modifier.size(12.dp))
            }
        }
    }
    Spacer(Modifier.height(12.dp))
}

/** One cast portrait: fixed 2:3 crop, softly desaturated, two-line name. */
@Composable private fun CastCard(actor:TitlePerson,onClick:()->Unit){
    val desaturate=remember{androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply{setToSaturation(.6f)})}
    Column(Modifier.width(82.dp).clickable(role=androidx.compose.ui.semantics.Role.Button,onClick=onClick)){
        AsyncImage(
            actor.photo,actor.name,contentScale=ContentScale.Crop,colorFilter=desaturate,
            modifier=Modifier.width(82.dp).height(104.dp).clip(RoundedCornerShape(10.dp)).background(StakSurface)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            actor.name,fontFamily=TextFont,fontWeight=FontWeight.Bold,fontSize=11.sp,lineHeight=14.sp,
            color=StakText,maxLines=2,overflow=TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(3.dp))
        Text(actor.role,fontFamily=TextFont,fontSize=10.sp,lineHeight=13.sp,color=StakTextMuted,maxLines=1,overflow=TextOverflow.Ellipsis)
    }
}

internal data class CrewGroup(val role:String,val people:List<TitlePerson>)

internal fun crewGroups(crew:List<TitlePerson>,isSeries:Boolean):List<CrewGroup>{
    fun pick(vararg needles:String)=crew.filter{entry->needles.any{entry.role.contains(it,ignoreCase=true)}}.distinctBy{it.name}
    val lead=pick(if(isSeries)"Creator" else "Director")
    val writers=pick("Writer","Screenplay")
    val composer=pick("Composer","Music")
    return buildList {
        if(lead.isNotEmpty())add(CrewGroup(if(isSeries)"Created by" else "Director",lead))
        if(writers.isNotEmpty())add(CrewGroup("Writer",writers))
        if(composer.isNotEmpty())add(CrewGroup("Composer",composer))
    }.take(3)
}

@Composable private fun CrewChip(group:CrewGroup,onClick:()->Unit){
    val names=group.people.map{it.name}
    val label=if(names.size>2)names.take(2).joinToString(", ")+" +${names.size-2}" else names.joinToString(", ")
    app.stak.nativeapp.ui.components.FrostedSurface(Modifier.heightIn(min = 40.dp), RoundedCornerShape(12.dp)) {
        Row(
            Modifier.fillMaxSize()
                .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text("${group.role} · ", fontFamily = TextFont, fontSize = 10.sp, color = StakTextMuted, maxLines = 1)
            Text(label, fontFamily = TextFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = StakText, maxLines = 1)
        }
    }
}

/** One large still with two smaller ones; every tile keeps a 16:9 crop. */
@Composable private fun GalleryMosaic(gallery:List<String>,onOpen:(String)->Unit){
    BoxWithConstraints(Modifier.fillMaxWidth()){
        val gap=8.dp
        val bigWidth=if(gallery.size>=3)maxWidth*.66f else maxWidth
        val bigHeight=bigWidth*9f/16f
        val smallWidth=maxWidth-bigWidth-gap
        val smallHeight=(bigHeight-gap)/2
        Row(horizontalArrangement=Arrangement.spacedBy(gap)){
            AsyncImage(
                gallery.first(),"View artwork 1",contentScale=ContentScale.Crop,
                modifier=Modifier.width(bigWidth).height(bigHeight).clip(RoundedCornerShape(10.dp)).background(StakSurface).clickable{onOpen(gallery.first())}
            )
            if(gallery.size>=3){
                Column(verticalArrangement=Arrangement.spacedBy(gap)){
                    listOf(1,2).forEach{index->
                        gallery.getOrNull(index)?.let{picture->
                            AsyncImage(
                                picture,"View artwork ${index+1}",contentScale=ContentScale.Crop,
                                modifier=Modifier.width(smallWidth).height(smallHeight).clip(RoundedCornerShape(10.dp)).background(StakSurface).clickable{onOpen(picture)}
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun PersonSheet(person: TitlePerson, onDismiss: () -> Unit, onOpenTitle: (MediaItem) -> Unit) {
    var movies by remember(person.id) { mutableStateOf<List<MediaItem>>(emptyList()) }
    var error by remember(person.id) { mutableStateOf(false) }
    var loading by remember(person.id) { mutableStateOf(true) }
    var revision by remember { mutableIntStateOf(0) }
    LaunchedEffect(person.id, revision) {
        loading = true; error = false
        try { movies = DirectServices.filmography(person.id) } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { error = true } finally { loading = false }
    }
    GlassDialog(onDismiss = onDismiss) {
        app.stak.nativeapp.ui.components.SmoothDialogWindow()
        Column(Modifier.fillMaxWidth().heightIn(max = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp*.82f).verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text(person.name, fontFamily = DisplayFont, fontWeight = FontWeight.Black, fontSize = 28.sp, color = StakText)
            Text(person.role, fontFamily = TextFont, fontSize = 13.sp, color = StakTextMuted)
            Spacer(Modifier.height(20.dp)); ExtrasHeading("Filmography")
            if (loading) Text("Loading filmographyâ€¦", color = StakTextMuted)
            if (error) { Text("Filmography could not load.", color = StakTextMuted); StakButton("Retry", { revision++ }) }
            movies.chunked(3).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { row.forEach { title -> StakPosterCard(title, { onOpenTitle(title) }, Modifier.weight(1f)) }; repeat(3-row.size) { Spacer(Modifier.weight(1f)) } }; Spacer(Modifier.height(16.dp)) }
            if (!loading && !error && movies.isEmpty()) Text("No titles returned.", color = StakTextMuted)
            StakButton("Close", onDismiss)
        }
    }
}

/** PEOPLE tab: cast rail, crew chips and the existing cast/credits dialogs and person sheet. */
@Composable internal fun DetailPeopleTab(details: TitleDetails?, media: MediaItem, onOpenTitle: (MediaItem) -> Unit, startNumber: Int = 1) {
    var person by remember(media.mediaKey) { mutableStateOf<TitlePerson?>(null) }
    var allCredits by remember(media.mediaKey) { mutableStateOf(false) }
    var allCast by remember(media.mediaKey) { mutableStateOf(false) }
    val cast = details?.cast.orEmpty()
    val crew = details?.crew.orEmpty()
    val crewGroupsList = crewGroups(crew, media.isSeries)
    var slot = startNumber
    val castNumber = if (cast.isNotEmpty()) slot++ else null
    val crewGroupNumber = if (crewGroupsList.isNotEmpty()) slot++ else null
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp)) {
        if (cast.isEmpty() && crew.isEmpty()) {
            StakState("No people listed", "Cast and crew were not returned by the provider.")
        }
        if (cast.isNotEmpty()) {
            ExtrasHeadingRow("Cast", "All cast", { allCast = true }, castNumber)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(cast, key = { "${it.id}:${it.role}" }, contentType = { "cast" }) { actor ->
                    CastCard(actor) { person = actor }
                }
            }
        }
        if (crew.isNotEmpty()) {
            if (cast.isNotEmpty()) Spacer(Modifier.height(24.dp))
            ExtrasHeadingRow("Crew", "All credits", { allCredits = true }, crewGroupNumber)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                crewGroupsList.forEach { group ->
                    CrewChip(group) { group.people.firstOrNull()?.let { person = it } }
                }
            }
        }
    }
    if (allCast) GlassAlertDialog({ allCast = false }, title = { Text("Cast", fontFamily = DisplayFont) }, text = {
        Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (cast.isEmpty()) Text("No cast information returned by the provider.", fontFamily = TextFont, fontSize = 12.sp, color = StakTextMuted)
            cast.forEach { actor ->
                Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { allCast = false; person = actor }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(actor.name, Modifier.weight(1f), fontFamily = TextFont, fontSize = 12.sp, color = StakText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(actor.role, Modifier.weight(.8f), fontFamily = TextFont, fontSize = 11.sp, color = StakTextMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }, confirmButton = { StakButton("Close", { allCast = false }) })
    if (allCredits) GlassAlertDialog({ allCredits = false }, title = { Text("All credits", fontFamily = DisplayFont) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            details?.crew.orEmpty().forEach { credit ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { allCredits = false; person = credit }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(credit.name, Modifier.weight(1f), fontFamily = TextFont, fontSize = 12.sp, color = StakText)
                    Text(credit.role, Modifier.weight(.7f), fontFamily = TextFont, fontSize = 11.sp, color = StakTextMuted)
                }
            }
        }
    }, confirmButton = { StakButton("Close", { allCredits = false }) })
    person?.let { p -> PersonSheet(p, onDismiss = { person = null }, onOpenTitle = { person = null; onOpenTitle(it) }) }
}

/** MORE tab: details spec grid, similar titles / collection and the gallery mosaic. */
@Composable internal fun DetailMoreTab(details: TitleDetails?, media: MediaItem, onOpenTitle: (MediaItem) -> Unit, startNumber: Int = 1) {
    var selectedImage by remember(media.mediaKey) { mutableStateOf<String?>(null) }
    val gallery = (details?.gallery.orEmpty().ifEmpty { listOfNotNull(media.background, media.poster) }).distinct()
    val specs = buildList {
        details?.status?.takeIf { it.isNotBlank() }?.let { add("STATUS" to it.replaceFirstChar { c -> c.uppercase() }) }
        details?.originalTitle?.takeIf { it.isNotBlank() }?.let { add("ORIGINAL TITLE" to it) }
        details?.originalLanguage?.takeIf { it.isNotBlank() }?.let { add("LANGUAGE" to it) }
        details?.originCountry?.takeIf { it.isNotEmpty() }?.let { add("COUNTRY" to it.joinToString(", ")) }
        if (!media.isSeries) {
            details?.budget?.takeIf { it > 0 }?.let { add("BUDGET" to "$" + String.format(java.util.Locale.US, "%,d", it)) }
            details?.revenue?.takeIf { it > 0 }?.let { add("REVENUE" to "$" + String.format(java.util.Locale.US, "%,d", it)) }
        }
    }
    val rails = listOf("Collection" to details?.collection.orEmpty(), "Similar titles" to details?.related.orEmpty()).filter { it.second.isNotEmpty() }
    var slot = startNumber
    val specsNumber = if (specs.isNotEmpty()) slot++ else null
    val railNumbers = rails.map { it.first to slot++ }.toMap()
    val galleryNumber = if (gallery.isNotEmpty()) slot++ else null
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp)) {
        if (specs.isEmpty() && rails.all { it.second.isEmpty() } && gallery.isEmpty()) {
            StakState("No extra details", "The provider did not return more information for this title.")
        }
        if (specs.isNotEmpty()) {
            ExtrasHeadingRow("Details", null, null, specsNumber)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                specs.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (label, value) ->
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(StakSurface)
                                    .border(1.dp, StakText.copy(alpha = .10f), RoundedCornerShape(10.dp)).padding(10.dp)
                            ) {
                                Text(label, fontFamily = TextFont, fontSize = 7.5.sp, letterSpacing = .8.sp, color = StakTextMuted)
                                Spacer(Modifier.height(4.dp))
                                Text(value, fontFamily = TextFont, fontSize = 11.sp, lineHeight = 15.sp, color = StakText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
        rails.forEach { (heading, titles) ->
            if (titles.isNotEmpty()) {
                ExtrasHeadingRow(heading, null, null, railNumbers[heading])
                Spacer(Modifier.height(6.dp))
                BoxWithConstraints {
                    val width = (maxWidth - 24.dp) / 3
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(titles, key = { "${it.type}:${it.id}" }, contentType = { "related" }) { item ->
                            StakPosterCard(item, { onOpenTitle(item) }, Modifier.width(width))
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
        if (gallery.isNotEmpty()) {
            ExtrasHeadingRow("Gallery", "${gallery.size} photos", null, galleryNumber)
            Spacer(Modifier.height(6.dp))
            GalleryMosaic(gallery) { selectedImage = it }
        }
    }
    selectedImage?.let { picture ->
        GalleryLightbox(media.name, gallery, picture) { selectedImage = null }
    }
}

/** Full-screen gallery pager: swipe between stills with a quiet counter; tap close returns. */
@Composable private fun GalleryLightbox(title: String, gallery: List<String>, initial: String, onDismiss: () -> Unit) {
    val start = gallery.indexOf(initial).coerceAtLeast(0)
    val pager = androidx.compose.foundation.pager.rememberPagerState(initialPage = start, pageCount = { gallery.size })
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        SmoothDialogWindow()
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .96f))) {
            androidx.compose.foundation.pager.HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                AsyncImage(gallery[page], "$title artwork ${page + 1}", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 56.dp))
            }
            Row(Modifier.align(Alignment.TopCenter).statusBarsPadding().fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${(pager.currentPage + 1).toString().padStart(2, '0')} / ${gallery.size.toString().padStart(2, '0')}", Modifier.weight(1f), fontFamily = TextFont, fontSize = 10.sp, letterSpacing = 1.sp, color = StakText)
                StakButton("Close", onDismiss, compact = true, variant = StakButtonVariant.Ghost)
            }
            Text(title.uppercase(), Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(20.dp), fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, letterSpacing = .6.sp, color = StakTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable fun EpisodeDetailsSheet(media: MediaItem, episode: Episode, onDismiss: () -> Unit, onToggleWatched: () -> Unit, onFindSources: () -> Unit, showWatchedToggle: Boolean = false, watchedAt: Long? = null, onEditWatchedDate: (() -> Unit)? = null) {
    var expanded by remember(episode.season,episode.episode) { mutableStateOf(false) }
    var rating by remember(episode.season,episode.episode) { mutableStateOf<Double?>(episode.imdbRating) }
    LaunchedEffect(media.mediaKey,episode.season,episode.episode) {
        try { if (media.imdbId != null) rating = MediaRepository().episodeRating(media.imdbId,episode) } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { }
    }
    GlassDialog(onDismiss = onDismiss) {
        app.stak.nativeapp.ui.components.SmoothDialogWindow()
        Column(Modifier.fillMaxWidth().heightIn(max=androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp*.82f).verticalScroll(rememberScrollState()).padding(16.dp)) {
            episode.image?.let { AsyncImage(it, episode.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(16f/9f)) }
            Spacer(Modifier.height(12.dp)); Text(episode.name, fontFamily = DisplayFont, fontWeight = FontWeight.Black, fontSize = 24.sp, color = StakText)
            Text("${media.name} · S${episode.season} E${episode.episode}${episode.released?.let { " · ${it.take(10)}" }.orEmpty()}", fontFamily = TextFont, fontSize = 12.sp, color = StakTextMuted)
            Spacer(Modifier.height(12.dp)); if (rating != null) RatingBadge(rating) else Text("IMDb episode rating unavailable", fontFamily = TextFont, fontSize = 10.sp, color = StakTextMuted)
            Spacer(Modifier.height(12.dp)); Text(episode.overview ?: "No episode synopsis is available from the configured providers.", fontFamily = TextFont, fontSize = 12.sp, lineHeight = 19.sp, color = StakTextSoft, maxLines = if (expanded) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis)
            if (episode.overview.orEmpty().length > 180) StakButton(if (expanded) "Less synopsis" else "Full synopsis", { expanded = !expanded }, variant = StakButtonVariant.Ghost)
            Spacer(Modifier.height(12.dp))
            if (showWatchedToggle) {
                if (episode.watched) {
                    val meta = watchDateMeta(watchedAt)
                    Text(
                        "Watched${meta?.let { " · $it" }.orEmpty()}",
                        fontFamily = TextFont, fontSize = 9.5.sp, letterSpacing = .8.sp, color = StakAccentInk,
                    )
                    Spacer(Modifier.height(6.dp))
                }
                StakButton(
                    if (episode.watched) "Watched" else "Mark watched",
                    onToggleWatched,
                    variant = if (episode.watched) StakButtonVariant.Primary else StakButtonVariant.Outlined,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (episode.watched && onEditWatchedDate != null) {
                    Spacer(Modifier.height(6.dp))
                    StakButton("Edit watch date", onEditWatchedDate, variant = StakButtonVariant.Ghost, modifier = Modifier.fillMaxWidth())
                }
            } else {
                Text(if (episode.watched) "Watched" else "Not watched", fontFamily = TextFont, fontSize = 11.sp, color = StakTextMuted)
            }
            Spacer(Modifier.height(16.dp)); StakButton("Find episode sources", onFindSources, enabled = media.mediaKey.matches(Regex("tt\\d+")), variant = StakButtonVariant.Primary, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp)); StakButton("Close", onDismiss)
        }
    }
}
