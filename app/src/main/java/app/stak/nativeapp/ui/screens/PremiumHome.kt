@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class,androidx.compose.animation.ExperimentalSharedTransitionApi::class,androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package app.stak.nativeapp.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.*
import coil.compose.AsyncImage
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import app.stak.nativeapp.data.catalog.CinematicArtwork
import app.stak.nativeapp.data.catalog.HomeSection
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.net.text
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import app.stak.nativeapp.data.catalog.cinematicImage
import app.stak.nativeapp.data.catalog.cinematicImageFallback

/** Duplicate end pages make last → first identical to every adjacent dissolve. */
@Composable internal fun HeroCarousel(
    items:List<MediaItem>,onOpenTitle:(MediaItem)->Unit,
    sharedScope:SharedTransitionScope?,animatedScope:AnimatedVisibilityScope?,
    reducedMotion:Boolean,autoPlay:Boolean=true,modifier:Modifier=Modifier
){
    if(items.isEmpty())return
    val count=items.size
    val reduced=reducedMotion||LocalReducedMotion.current
    val pager=rememberPagerState(initialPage=if(count>1)1 else 0,pageCount={if(count>1)count+2 else 1})
    fun itemAt(page:Int)=items[if(count>1)Math.floorMod(page-1,count)else 0]
    val index=if(count>1)Math.floorMod(pager.currentPage-1,count)else 0
    val current=items[index]
    val scope=rememberCoroutineScope()
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val motion=LocalCinematicMotion.current
    val interaction=remember{MutableInteractionSource()}
    val pressed by interaction.collectIsPressedAsState()
    val autoAllowed=autoPlay&&!reduced&&count>1&&lifecycle.isAtLeast(Lifecycle.State.RESUMED)&&(motion?.dialogs?:0)==0&&!pressed
    val ids=remember(items){items.map{it.mediaKey}}
    val palette=LocalCinematicPalette.current
    LaunchedEffect(current.mediaKey,current.cinematicImage){palette?.value=current.cinematicImage}
    LaunchedEffect(pager.settledPage,pager.isScrollInProgress,count){
        if(count>1&&!pager.isScrollInProgress)when(pager.settledPage){0->pager.scrollToPage(count);count+1->pager.scrollToPage(1)}
    }
    LaunchedEffect(autoAllowed,pager.settledPage,ids){
        if(autoAllowed){delay(8500);if(!pager.isScrollInProgress)pager.animateScrollToPage((pager.currentPage+1).coerceAtMost(count+1),animationSpec=tween(StakMotion.Hero,easing=StakMotion.Ease))}
    }
    val height=homeHeroHeight(LocalConfiguration.current.screenHeightDp,androidx.compose.ui.platform.LocalDensity.current.fontScale).dp
    val projector=remember{NativeRuntime.settings.projectorHero}
    Box(modifier.fillMaxWidth().height(height).testTag("home-hero").clickable(interactionSource=interaction,indication=null) { onOpenTitle(current) }
        .semantics{stateDescription="Featured ${index+1} of $count"}){
        Box(Modifier.fillMaxSize().graphicsLayer{compositingStrategy=CompositingStrategy.Offscreen;clip=true}.drawWithCache{
            val mask=Brush.verticalGradient(0f to Color.White,.30f to Color.White,.50f to Color.White.copy(alpha=.94f),.68f to Color.White.copy(alpha=.70f),.84f to Color.White.copy(alpha=.30f),1f to Color.Transparent)
            onDrawWithContent{drawContent();drawRect(mask,blendMode=BlendMode.DstIn)}
        }){
        HorizontalPager(pager,Modifier.fillMaxSize(),beyondViewportPageCount=1,key={page->"$page:${itemAt(page).mediaKey}"}){page->
            val item=itemAt(page)
            // Cancel the pager's layout translation: pictures blend in one canvas
            // instead of splitting the hero into two sliding halves.
            Box(Modifier.fillMaxSize().graphicsLayer{
                val offset=(pager.currentPage-page)+pager.currentPageOffsetFraction
                translationX=offset*size.width
                alpha=(1f-abs(offset)).coerceIn(0f,1f)
            }){
                val shared=if(page==pager.settledPage)Modifier.stakSharedElement(sharedScope,animatedScope,"hero-${item.mediaKey}")else Modifier
                val artLayer=Modifier.fillMaxSize().then(shared).graphicsLayer{
                    val offset=(pager.currentPage-page)+pager.currentPageOffsetFraction
                    transformOrigin=TransformOrigin(.5f,0f)
                    scaleX=if(reduced)1f else 1f+abs(offset)*.02f;scaleY=scaleX
                    translationX=if(reduced)0f else offset*size.width*.045f
                }
                if(projector)app.stak.nativeapp.ui.components.ProjectorArtwork(item.cinematicImage,null,artLayer,alignment=Alignment.TopCenter,fallbackModel=item.cinematicImageFallback,animate=!reduced)
                else StakArtwork(item.cinematicImage,null,artLayer,alignment=Alignment.TopCenter,fallbackModel=item.cinematicImageFallback)
            }
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha=.56f),.22f to Color.Transparent,.48f to Color.Black.copy(alpha=.08f),.72f to Color.Black.copy(alpha=.56f),1f to Color.Black.copy(alpha=.86f))))
        }
        AnimatedContent(current,Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start=28.dp,end=28.dp,bottom=46.dp),
            contentKey={it.mediaKey},
            transitionSpec={
                if(reduced)fadeIn(tween(StakMotion.Quick)) togetherWith fadeOut(tween(StakMotion.Quick))
                else (fadeIn(tween(StakMotion.Slow,100))+slideInVertically(tween(StakMotion.Slow,easing=StakMotion.Ease)){it/9}) togetherWith
                    (fadeOut(tween(StakMotion.Standard))+slideOutVertically(tween(StakMotion.Standard)){-it/12})
            },label="hero-title-dissolve"){title->
            Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){
                val logoUrl=title.logo ?: CinematicArtwork.metahubLogo(title.imdbId)
                var failed by remember(logoUrl){mutableStateOf(false)}
                if(title.heroTextless){
                    Box(Modifier.widthIn(max=288.dp).fillMaxWidth().height(62.dp).testTag("home-hero-brand"),contentAlignment=Alignment.Center){
                        if(logoUrl!=null&&!failed)AsyncImage(CinematicArtwork.original(logoUrl),title.name,contentScale=ContentScale.Fit,alignment=Alignment.Center,onError={failed=true},modifier=Modifier.fillMaxSize())
                        else Text(title.name.uppercase(),fontFamily=DisplayFont,fontWeight=FontWeight.ExtraBold,fontSize=19.sp,lineHeight=24.sp,letterSpacing=.5.sp,color=Color.White,maxLines=2,overflow=TextOverflow.Ellipsis,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
                val facts=listOfNotNull(
                    title.year,
                    if(title.isSeries)"SERIES" else null,
                    if(title.isSeries)title.season?.let{"S${it.toString().padStart(2,'0')}"} else null,
                    if(!title.isSeries)title.runtime else null,
                    title.genres.firstOrNull()
                )
                FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp,Alignment.CenterHorizontally),verticalArrangement=Arrangement.spacedBy(5.dp)){
                    Text(facts.joinToString(" · "),fontFamily=TextFont,fontSize=11.sp,lineHeight=19.sp,color=Color(0xE8FFFFFF),textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                    title.certification?.takeIf{it.isNotBlank()}?.let{HeroCertification(it,Modifier.padding(top=1.dp))}
                }
                Text("OPEN ›",fontFamily=TextFont,fontSize=9.5.sp,letterSpacing=.9.sp,color=Color.White.copy(alpha=.85f))
            }
        }
        if(count>1)androidx.compose.foundation.lazy.LazyRow(
            Modifier.align(Alignment.BottomCenter).widthIn(max=320.dp).fillMaxWidth().height(44.dp),
            horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){
            items(count){position->
                val width=animateDpAsState(if(index==position)16.dp else 4.dp,if(reduced)snap()else tween(StakMotion.Slow,easing=StakMotion.Ease),label="hero-page-mark")
                Box(Modifier.size(44.dp).semantics{contentDescription="Show featured title ${position+1}";selected=index==position}.clickable{
                    scope.launch{pager.animateScrollToPage(position+1,animationSpec=tween(if(reduced)0 else StakMotion.Hero,easing=StakMotion.Ease))}
                },contentAlignment=Alignment.Center){
                    val ink=if(index==position)StakAccent else Color.White.copy(alpha=.42f)
                    Box(Modifier.width(width.value).height(4.dp).clip(androidx.compose.foundation.shape.CircleShape).background(ink))
                }
            }
        }
    }
}

/**
 * Type-first hero: the wordmark, facts and OPEN sit in the left column, the textless poster
 * fills the right one behind a hairline. The poster breathes (Ken Burns + a light sweep)
 * instead of scrolling; the pager itself slides, so a page change brings the next poster in.
 */
@Composable internal fun HeroTypeFirst(
    items:List<MediaItem>,onOpenTitle:(MediaItem)->Unit,
    reducedMotion:Boolean,autoPlay:Boolean=true,modifier:Modifier=Modifier,
    onHeroPage:(MediaItem)->Unit = {},
){
    if(items.isEmpty())return
    val count=items.size
    val reduced=reducedMotion||LocalReducedMotion.current
    val pager=rememberPagerState(initialPage=0,pageCount={count})
    val scope=rememberCoroutineScope()
    LaunchedEffect(pager.settledPage,items){
        items.getOrNull(pager.settledPage.coerceIn(0,count-1))?.let(onHeroPage)
    }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val height=(LocalConfiguration.current.screenHeightDp*.40f).dp
    val latestAuto=rememberUpdatedState(autoPlay)
    // The backdrop changes only once the pager has actually landed on the new title: settledPage
    // flips mid-swipe, so the tint would otherwise arrive before the card.
    var tintItem by remember(items){ mutableStateOf(items.firstOrNull()) }
    // The colour follows the page as it turns (currentPage flips at the halfway point), so it is
    // already in place when the new title lands, forward and back alike.
    LaunchedEffect(pager.targetPage,items){
        tintItem=items.getOrNull(pager.targetPage.coerceIn(0,count-1))
    }
    // Warm the hero images once: posters and wordmarks land in Coil's cache, so a page is already
    // decoded by the time the pager reaches it.
    val imageContext=androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(items.map{it.mediaKey}){
        val loader=coil.Coil.imageLoader(imageContext)
        items.forEach{entry->
            listOfNotNull(entry.poster,entry.cinematicArtwork).distinct().forEach{url->
                loader.enqueue(coil.request.ImageRequest.Builder(imageContext).data(url).size(480,720).build())
            }
            listOfNotNull(entry.logo,CinematicArtwork.metahubLogo(entry.imdbId)).distinct().forEach{url->
                loader.enqueue(coil.request.ImageRequest.Builder(imageContext).data(url).size(400,160).build())
            }
        }
    }
    // A new shuffle starts at the first card instead of staying on an index that no longer means
    // the same title.
    LaunchedEffect(items.map{it.mediaKey}){ if(pager.currentPage!=0) pager.scrollToPage(0) }
    val ambientSource=rememberArtworkTint(tintItem?.poster)
    val ambient by animateColorAsState(ambientSource.value,tween(if(reduced)0 else StakMotion.Quick,easing=StakMotion.Ease),label="hero-ambient")
    // A bright poster used to wash the top of the page out: the field keeps the poster's hue but is
    // held under a luminance ceiling, and the page tint follows the darkened value.
    val glow=heroFieldTint(ambient)
    LaunchedEffect(glow){app.stak.nativeapp.ui.components.BackdropTint.tint=glow}
    // The glow breathes slowly while the hero is on screen; the state is read in the draw phase.
    val breath=if(autoPlay&&!reduced){
        val transition=rememberInfiniteTransition(label="hero-breath")
        transition.animateFloat(
            0f,1f,
            infiniteRepeatable(tween(StakMotion.Autoplay,easing=FastOutSlowInEasing),RepeatMode.Reverse),
            label="hero-breath-value"
        )
    }else null
    LaunchedEffect(count,reduced){
        if(reduced||count<=1)return@LaunchedEffect
        while(true){
            delay(StakMotion.Autoplay.toLong())
            if(latestAuto.value&&!pager.isScrollInProgress){
                pager.animateScrollToPage((pager.settledPage+1)%count,animationSpec=tween(StakMotion.Hero,easing=StakMotion.Ease))
            }
        }
    }
    Box(modifier.fillMaxWidth().height(height).testTag("home-hero")){
        Box(Modifier.fillMaxSize()
            .graphicsLayer{compositingStrategy=CompositingStrategy.Offscreen}
            .drawWithContent{
                drawContent()
                drawRect(Brush.verticalGradient(
                    0f to Color.White,.72f to Color.White,.86f to Color.White.copy(alpha=.55f),1f to Color.Transparent
                ),blendMode=BlendMode.DstIn)
            }
            .drawBehind{
                val pulse=breath?.value ?: 0f
                drawRect(Brush.radialGradient(
                    colors=listOf(glow.copy(alpha=.26f+.05f*pulse),glow.copy(alpha=.10f),Color.Transparent),
                    center=Offset(size.width*.22f,size.height*.48f),
                    radius=size.height*1.20f
                ))
                drawRect(Brush.radialGradient(
                    colors=listOf(glow.copy(alpha=.07f+.04f*pulse),Color.Transparent),
                    center=Offset(size.width*.86f,size.height*.18f),
                    radius=size.height*.90f
                ))
                // Keep the index, the logo and the synopsis legible over any poster.
                drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha=.32f),.42f to Color.Transparent))
            })
        HorizontalPager(pager,Modifier.fillMaxSize(),beyondViewportPageCount=1,key={page->items[page].mediaKey}){page->
            val title=items[page]
            val offset=(pager.currentPage-page)+pager.currentPageOffsetFraction
            Box(Modifier.fillMaxSize().clickable{onOpenTitle(title)}
                .semantics{stateDescription="Featured ${page+1} of $count"}
                .clipToBounds()
                .graphicsLayer{compositingStrategy=CompositingStrategy.Offscreen}
                // The hero dissolves into the background: no rule, no band, just a soft mask.
                .drawWithContent{
                    drawContent()
                    drawRect(Brush.verticalGradient(
                        0f to Color.White,.72f to Color.White,.86f to Color.White.copy(alpha=.55f),1f to Color.Transparent
                    ),blendMode=BlendMode.DstIn)
                }){
                HeroArtworkMotion(
                    model = title.cinematicImage,
                    fallback = title.cinematicImageFallback,
                    active = pager.currentPage == page,
                    reduced = reduced,
                    tint = glow,
                    modifier = Modifier.matchParentSize(),
                )
                // The editorial text sits on the artwork; a left-to-right scrim keeps it readable
                // without dimming the framed poster on the right.
                Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
                    0f to Color.Black.copy(alpha=.72f),
                    .46f to Color.Black.copy(alpha=.40f),
                    .76f to Color.Black.copy(alpha=.10f),
                    1f to Color.Transparent
                )))
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                    0f to Color.Black.copy(alpha=.34f),
                    .30f to Color.Transparent,
                    .80f to Color.Transparent
                )))
                Row(Modifier.fillMaxSize()){
                    // The editorial page: an index rule on top, the title block at the bottom, and
                    // the framed poster on the right. The entrance is three beats, drawn not composed.
                    val entrance=remember(title.mediaKey){Animatable(if(reduced)1f else 0f)}
                    LaunchedEffect(page,pager.currentPage,reduced){
                        if(reduced)entrance.snapTo(1f)
                        else if(pager.currentPage==page&&entrance.value<1f){
                            entrance.animateTo(1f,tween(StakMotion.Hero,easing=StakMotion.Ease))
                        }
                    }
                    Column(
                        Modifier.weight(1f).fillMaxHeight()
                            .padding(start=16.dp,end=10.dp,top=safeTopInset()+10.dp,bottom=46.dp),
                        verticalArrangement=Arrangement.Top
                    ){
                        Column{
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                                Text("FEATURED",fontFamily=TextFont,fontSize=7.sp,letterSpacing=1.6.sp,color=StakTextMuted)
                                Text(
                                    (page+1).toString().padStart(2,'0')+" / "+count.toString().padStart(2,'0'),
                                    fontFamily=TextFont,fontSize=7.sp,letterSpacing=1.6.sp,color=StakTextMuted
                                )
                            }
                            Spacer(Modifier.height(5.dp))
                            Box(Modifier.fillMaxWidth().height(1.dp).drawBehind{
                                val p=((entrance.value-.0f)/.32f).coerceIn(0f,1f)
                                drawLine(Color.White.copy(alpha=.10f),Offset(0f,size.height/2f),Offset(size.width,size.height/2f),1f)
                                drawLine(Color.White.copy(alpha=.32f),Offset(0f,size.height/2f),Offset(size.width*p,size.height/2f),1f)
                            })
                        }
                        Spacer(Modifier.height(20.dp))
                        Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
                            Box(Modifier.graphicsLayer{
                                val p=((entrance.value-.06f)/.36f).coerceIn(0f,1f)
                                alpha=p;translationY=(1f-p)*6.dp.toPx()
                            }){
                                if(title.heroTextless){
                                    val logoUrl=title.logo ?: CinematicArtwork.metahubLogo(title.imdbId)
                                    var failed by remember(logoUrl){mutableStateOf(false)}
                                    Box(Modifier.height(68.dp).widthIn(max=250.dp).fillMaxWidth().testTag("home-hero-brand"),contentAlignment=Alignment.CenterStart){
                                        if(logoUrl!=null&&!failed){
                                            val blur=(1f-entrance.value)*8f
                                            HeroLogoShine(
                                                active=pager.currentPage==page,
                                                reduced=reduced,
                                                modifier=Modifier.fillMaxSize().then(if(blur>.3f)Modifier.blur(blur.dp)else Modifier)
                                            ){
                                                AsyncImage(CinematicArtwork.original(logoUrl),title.name,contentScale=ContentScale.Fit,alignment=Alignment.CenterStart,onError={failed=true},modifier=Modifier.fillMaxSize())
                                            }
                                        }else Text(title.name.uppercase(),fontFamily=DisplayFont,fontWeight=FontWeight.ExtraBold,fontSize=26.sp,lineHeight=30.sp,color=StakText,maxLines=2,overflow=TextOverflow.Ellipsis)
                                    }
                                }else{
                                    Text(title.name.uppercase(),fontFamily=DisplayFont,fontWeight=FontWeight.ExtraBold,fontSize=26.sp,lineHeight=30.sp,color=StakText,maxLines=2,overflow=TextOverflow.Ellipsis)
                                }
                            }
                            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha=.35f)))
                            Box(Modifier.graphicsLayer{
                                alpha=((entrance.value-.40f)/.19f).coerceIn(0f,1f)
                            }){
                                Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
                                    val primary=if(title.isSeries){
                                        listOfNotNull(title.year,title.genres.firstOrNull()?.uppercase()).joinToString(" · ")
                                    }else{
                                        listOfNotNull(title.year,title.runtime).joinToString(" · ")
                                    }
                                    val secondary=if(title.isSeries){
                                        listOfNotNull(title.certification?.takeIf{it.isNotBlank()}?.uppercase()).joinToString(" · ")
                                    }else{
                                        listOfNotNull(title.genres.firstOrNull()?.uppercase(),title.certification?.takeIf{it.isNotBlank()}?.uppercase()).joinToString(" · ")
                                    }
                                    if(primary.isNotBlank())Text(primary,fontFamily=TextFont,fontSize=9.sp,letterSpacing=1.2.sp,color=StakTextSoft)
                                    if(secondary.isNotBlank())Text(secondary,fontFamily=TextFont,fontSize=8.5.sp,letterSpacing=1.2.sp,color=StakTextMuted)
                                    title.overview?.takeIf{it.isNotBlank()}?.let{overview->
                                        Text(
                                            overview,
                                            Modifier.padding(top=2.dp),
                                            fontFamily=TextFont,fontSize=8.5.sp,lineHeight=13.sp,
                                            color=StakTextMuted,maxLines=3,overflow=TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                    HeroEditorialPoster(title,offset,reduced)
                }
            }
        }
        if(count>1)Row(Modifier.align(Alignment.BottomCenter).padding(bottom=10.dp),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically){
            repeat(count){position->
                val width=animateDpAsState(if(position==pager.currentPage)18.dp else 4.dp,if(reduced)snap()else tween(StakMotion.Standard,easing=StakMotion.Ease),label="hero-tick")
                Box(Modifier.height(28.dp).widthIn(min=12.dp).clickable{scope.launch{pager.animateScrollToPage(position,animationSpec=tween(if(reduced)0 else StakMotion.Slow,easing=StakMotion.Ease))}},contentAlignment=Alignment.Center){
                    Box(Modifier.width(width.value).height(3.dp).clip(androidx.compose.foundation.shape.CircleShape)
                        .background(if(position==pager.currentPage)Color.White else Color.White.copy(alpha=.28f)))
                }
            }
        }
    }
}

/**
 * The framed poster of the editorial page: a 2:3 print in a thin frame with a plaque, drifting a
 * couple of dp with the pager. No tilt: the grid carries the page, the poster is the object.
 */
@Composable private fun HeroEditorialPoster(title:MediaItem,pageOffset:Float,reduced:Boolean){
    val art=title.poster ?: title.cinematicArtwork
    Column(
        Modifier.width(152.dp).fillMaxHeight()
            .padding(top=safeTopInset()+10.dp,end=16.dp,bottom=46.dp)
            .graphicsLayer{ translationX=if(reduced)0f else -pageOffset*6.dp.toPx() },
        verticalArrangement=Arrangement.Top
    ){
        Box(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(3.dp))
                .background(StakSurface)
                .border(1.dp,Color.White.copy(alpha=.16f),RoundedCornerShape(3.dp))
                .padding(6.dp)
                .testTag("hero-poster")
        ){
            Box(Modifier.fillMaxWidth().aspectRatio(2f/3f).clip(RoundedCornerShape(2.dp)).background(StakSurface)){
                StakArtwork(art,title.name,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
            }
        }
    }
}

@Composable internal fun HomeSpotlight(item:MediaItem,onOpen:()->Unit,sharedScope:SharedTransitionScope?,animatedScope:AnimatedVisibilityScope?,elementKey:String){
    val press=rememberPressMotion()
    var menu by remember(item.mediaKey){mutableStateOf(false)}
    Box(Modifier.fillMaxWidth().height(206.dp).pressMotion(press).clip(RoundedCornerShape(20.dp))
        .border(1.dp,Color.White.copy(alpha=.12f),RoundedCornerShape(20.dp))
        .combinedClickable(interactionSource=press.source,indication=androidx.compose.foundation.LocalIndication.current,onClick=onOpen,onLongClick={menu=true}).testTag("home-spotlight")){
        StakArtwork(item.background?:item.poster,null,Modifier.fillMaxSize().stakSharedElement(sharedScope,animatedScope,elementKey))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent,Color(0xF008090A)))))
        Row(Modifier.align(Alignment.BottomStart).padding(18.dp),verticalAlignment=Alignment.Bottom){
            Column(Modifier.weight(1f)){
                TitleBrand(item,Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp));Text((listOfNotNull(item.year)+item.genres.take(2)).joinToString(" · "),fontFamily=TextFont,fontSize=10.sp,color=StakTextMuted,maxLines=1)
            }
            PosterRank(1)
        }
    }
    PosterContextMenu(item,menu,{menu=false},onOpen)
}

/** Only adjacent enabled sections are paired; custom order/visibility survives. */
internal fun anticipatedPairStart(sections:List<HomeSection>):String? = sections.filter{it.enabled}.zipWithNext().firstOrNull{(a,b)->
    setOf(a.id,b.id)==setOf("anticipated_movie","anticipated_series")
}?.first?.id
