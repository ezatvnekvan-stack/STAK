@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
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
import app.stak.nativeapp.data.catalog.ImdbRating

@Composable private fun ExtrasHeading(text: String) { Text(text.uppercase(), fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, letterSpacing = .3.sp, color = StakText); Spacer(Modifier.height(12.dp)) }

@Composable fun TitleScoreRow(details:TitleDetails?,loading:Boolean=false){
    if(details==null)return
    if(details.imdbRating==null&&details.tomatoes==null&&details.metacritic==null&&details.letterboxd==null){
        // Unknown is not the same as unavailable: while the critic scores are still
        // on their way the slot shows a quiet placeholder instead of a false negative.
        Text(if(loading)"Â·Â·Â·" else "Ratings unavailable",fontFamily=TextFont,fontSize=11.sp,color=if(loading)StakTextFaint else StakTextMuted)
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
            ExtrasHeadingRow("Cast","All cast"){allCast=true}
            LazyRow(horizontalArrangement=Arrangement.spacedBy(10.dp)){
                items(cast,key={"${it.id}:${it.role}"},contentType={"cast"}){actor->
                    CastCard(actor){person=actor}
                }
            }
        }
        if(crew.isNotEmpty()){
            Spacer(Modifier.height(24.dp))
            ExtrasHeadingRow("Crew","All credits"){allCredits=true}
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
        details?.let { title ->
            if (title.awards?.isNotBlank() == true) AwardsBlock(title, media.mediaKey)
            title.parental?.let { guide -> ParentalGuideTiles(guide, media.mediaKey) }
        }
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

@Composable private fun ExtrasHeadingRow(title:String, action:String?, onAction:(()->Unit)?){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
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

private data class CrewGroup(val role:String,val people:List<TitlePerson>)

private fun crewGroups(crew:List<TitlePerson>,isSeries:Boolean):List<CrewGroup>{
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
    Row(
        Modifier.heightIn(min=40.dp).glassSurface(RoundedCornerShape(12.dp))
            .clickable(role=androidx.compose.ui.semantics.Role.Button,onClick=onClick)
            .padding(horizontal=12.dp,vertical=9.dp),
        verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(5.dp)
    ){
        Text("${group.role} Â· ",fontFamily=TextFont,fontSize=10.sp,color=StakTextMuted,maxLines=1)
        Text(label,fontFamily=TextFont,fontWeight=FontWeight.Bold,fontSize=11.sp,color=StakText,maxLines=1)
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

@Composable fun EpisodeDetailsSheet(media: MediaItem, episode: Episode, onDismiss: () -> Unit, onToggleWatched: () -> Unit, onFindSources: () -> Unit) {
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
            Text("${media.name} Â· S${episode.season} E${episode.episode}${episode.released?.let { " Â· ${it.take(10)}" }.orEmpty()}", fontFamily = TextFont, fontSize = 12.sp, color = StakTextMuted)
            Spacer(Modifier.height(12.dp)); if (rating != null) RatingBadge(rating) else Text("IMDb episode rating unavailable", fontFamily = TextFont, fontSize = 10.sp, color = StakTextMuted)
            Spacer(Modifier.height(12.dp)); Text(episode.overview ?: "No episode synopsis is available from the configured providers.", fontFamily = TextFont, fontSize = 12.sp, lineHeight = 19.sp, color = StakTextSoft, maxLines = if (expanded) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis)
            if (episode.overview.orEmpty().length > 180) StakButton(if (expanded) "Less synopsis" else "Full synopsis", { expanded = !expanded }, variant = StakButtonVariant.Ghost)
            Spacer(Modifier.height(12.dp)); Text(if(episode.watched)"Watched"else "Not watched",fontFamily=TextFont,fontSize=11.sp,color=StakTextMuted)
            Spacer(Modifier.height(16.dp)); StakButton("Find episode sources", onFindSources, enabled = media.mediaKey.matches(Regex("tt\\d+")), variant = StakButtonVariant.Primary, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp)); StakButton("Close", onDismiss)
        }
    }
}

/**
 * Awards, one row per organisation: a white line glyph, the name and the count. The full
 * sentence stays underneath in muted text, so an award this reader does not know still shows.
 */
@Composable private fun AwardsBlock(details: TitleDetails, mediaKey: String) {
    val awards = remember(details.awards) { parseAwards(details.awards) }
    val sentence = remember(details.awards) { awardSentence(details.awards) }
    if (awards.isEmpty() && sentence == null) return
    var open by remember(mediaKey) { mutableStateOf(false) }
    val reduced = LocalReducedMotion.current
    Spacer(Modifier.height(24.dp))
    Column(Modifier.fillMaxWidth()) {
        ExtrasHeadingRow("Awards", null, null)
        Column(Modifier.fillMaxWidth().animateContentSize(if (reduced) snap() else tween(StakMotion.Standard, easing = StakMotion.Ease))) {
            val shown = if (open) awards else awards.take(3)
            shown.forEach { award ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) { AwardGlyph(award.organisation) }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        award.organisation.uppercase(), Modifier.weight(1f),
                        fontFamily = TextFont, fontSize = 9.5.sp, letterSpacing = .9.sp, color = StakTextSoft
                    )
                    Text(
                        listOfNotNull(award.count.toString(), award.year?.toString()).joinToString(" · "),
                        fontFamily = TextFont, fontSize = 12.sp, color = StakText
                    )
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .08f)))
            }
            if (awards.size > 3) {
                Row(
                    Modifier.fillMaxWidth().clickable { open = !open }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (open) "Show less" else "${awards.size - 3} more",
                        Modifier.weight(1f), fontFamily = TextFont, fontSize = 9.5.sp, letterSpacing = .9.sp, color = StakTextMuted
                    )
                    Icon(if (open) Lucide.ChevronDown else Lucide.ChevronRight, null, Modifier.size(13.dp), tint = StakTextMuted)
                }
            }
        }
        sentence?.let {
            Spacer(Modifier.height(10.dp))
            var full by remember(mediaKey) { mutableStateOf(false) }
            Text(
                it, Modifier.fillMaxWidth().clickable { full = !full },
                fontFamily = TextFont, fontSize = 10.sp, lineHeight = 17.sp, color = StakTextMuted,
                maxLines = if (full) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** White line glyphs: a statuette, a winged Emmy, a globe, and a laurel for everything else. */
@Composable private fun AwardGlyph(organisation: String) {
    val kind = organisation.lowercase()
    androidx.compose.foundation.Canvas(Modifier.size(16.dp)) {
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.1.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
        val w = size.width
        val h = size.height
        when {
            "oscar" in kind -> {
                // Statuette: head, shoulders, tapering body, base.
                drawCircle(StakText, radius = w * .13f, center = Offset(w * .5f, h * .14f), style = stroke)
                drawLine(StakText, Offset(w * .34f, h * .38f), Offset(w * .66f, h * .38f), strokeWidth = 1.1.dp.toPx())
                drawLine(StakText, Offset(w * .5f, h * .38f), Offset(w * .5f, h * .78f), strokeWidth = 1.1.dp.toPx())
                drawLine(StakText, Offset(w * .34f, h * .82f), Offset(w * .66f, h * .82f), strokeWidth = 1.1.dp.toPx())
            }
            "emmy" in kind -> {
                // Winged atom: a centre dot and two swept wings.
                drawCircle(StakText, radius = w * .1f, center = Offset(w * .5f, h * .5f), style = stroke)
                drawArc(StakText, 200f, 140f, false, topLeft = Offset(w * .06f, h * .3f), size = androidx.compose.ui.geometry.Size(w * .55f, h * .4f), style = stroke)
                drawArc(StakText, -20f, 140f, false, topLeft = Offset(w * .39f, h * .3f), size = androidx.compose.ui.geometry.Size(w * .55f, h * .4f), style = stroke)
            }
            "globe" in kind -> {
                drawCircle(StakText, radius = h * .38f, center = Offset(w * .5f, h * .5f), style = stroke)
                drawOval(StakText, topLeft = Offset(w * .32f, h * .12f), size = androidx.compose.ui.geometry.Size(w * .36f, h * .76f), style = stroke)
                drawLine(StakText, Offset(w * .12f, h * .5f), Offset(w * .88f, h * .5f), strokeWidth = 1.1.dp.toPx())
            }
            else -> {
                // Laurel: two leaves facing outward.
                drawArc(StakText, 120f, 120f, false, topLeft = Offset(w * .08f, h * .16f), size = androidx.compose.ui.geometry.Size(w * .7f, h * .7f), style = stroke)
                drawArc(StakText, -60f, 120f, false, topLeft = Offset(w * .22f, h * .16f), size = androidx.compose.ui.geometry.Size(w * .7f, h * .7f), style = stroke)
            }
        }
    }
}

/**
 * The parental guide as four tiles, open from the start: category, level and a 3 dp severity
 * bar. Tapping a tile opens its reason in place, so a spoiler-heavy sentence is a choice.
 */
@Composable private fun ParentalGuideTiles(guide: ParentalGuide, mediaKey: String) {
    var openTile by remember(mediaKey, guide) { mutableStateOf<String?>(null) }
    val reduced = LocalReducedMotion.current
    Spacer(Modifier.height(24.dp))
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Parental guide".uppercase(), Modifier.weight(1f), fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, letterSpacing = .3.sp, color = StakText)
            guide.age?.let {
                Box(Modifier.border(1.dp, StakTextMuted.copy(alpha = .55f), RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 2.dp)) {
                    Text("$it+", fontFamily = TextFont, fontSize = 9.sp, color = StakText)
                }
                Spacer(Modifier.width(8.dp))
            }
            guide.source?.let { Text(parentalSourceLabel(it), fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = .8.sp, color = StakTextMuted) }
        }
        Spacer(Modifier.height(12.dp))
        val categories = guide.categories.take(4)
        categories.chunked(2).forEachIndexed { rowIndex, pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEachIndexed { columnIndex, category ->
                    val key = category.key + rowIndex + columnIndex
                    val isOpen = openTile == key
                    Column(
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(StakSurface2)
                            .border(1.dp, Color.White.copy(alpha = .08f), RoundedCornerShape(8.dp))
                            .clickable { openTile = if (isOpen) null else key }
                            .padding(10.dp)
                            .animateContentSize(if (reduced) snap() else tween(StakMotion.Standard, easing = StakMotion.Ease))
                    ) {
                        Text(category.label.uppercase(), fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = .9.sp, color = StakTextMuted)
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                category.level.uppercase().ifBlank { "RATED" },
                                fontFamily = TextFont, fontSize = 9.5.sp, letterSpacing = .8.sp,
                                color = if (category.score >= 4) StakAccent else StakText
                            )
                            Spacer(Modifier.weight(1f))
                            Icon(if (isOpen) Lucide.ChevronDown else Lucide.ChevronRight, null, Modifier.size(11.dp), tint = StakTextMuted.copy(alpha = .7f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = .12f))) {
                            Box(
                                Modifier.fillMaxWidth(category.score / 5f).fillMaxHeight()
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (category.score >= 4) StakAccent else StakText)
                            )
                        }
                        if (isOpen) {
                            category.summary?.let {
                                Spacer(Modifier.height(8.dp))
                                Text(it, fontFamily = TextFont, fontSize = 10.sp, lineHeight = 16.sp, color = StakTextMuted)
                            }
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
            if (rowIndex < categories.chunked(2).size - 1) Spacer(Modifier.height(8.dp))
        }
    }
}

private fun parentalSourceLabel(source: String): String = when (source.lowercase()) {
    "csm", "commonsense", "commonsensemedia" -> "Common Sense Media"
    else -> source.uppercase()
}
