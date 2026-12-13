@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.ui.components.StakMotion
import app.stak.nativeapp.ui.components.LocalReducedMotion
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween

import androidx.compose.foundation.layout.*
import androidx.compose.animation.animateContentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.TitleDetails
import app.stak.nativeapp.data.catalog.titleFactsLine
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.net.text
import app.stak.nativeapp.data.tracking.runtimeMinutes

/**
 * Genres first, then one compact wrapping line for film and series facts.
 *
 * The year, the runtime (or the season count) and the age rating share a single
 * run of Azeret Mono separated by " · " — no serif stamp, no second frame next to
 * the IMDb mark, and no vertical rule, so the line reads as one sentence and the
 * score stays the only thing the eye is asked to find.
 */
@Composable internal fun TitleMetadata(media:MediaItem,details:TitleDetails?,modifier:Modifier=Modifier,ratingsLoading:Boolean=false){
    val runtime=media.runtime?.takeIf{it.isNotBlank()}?.let(::runtimeMinutes)
    val seasons=if(media.isSeries&&runtime==null)details?.seasons?.count{it>0}?.takeIf{it>0}?.let{"$it ${if(it==1)"season"else "seasons"}"}else null
    val certification=(details?.certification?:media.certification)?.takeIf{it.isNotBlank()}
    val status=app.stak.nativeapp.data.catalog.titleStatusLabel(details?.status,details?.seriesType,media.isSeries)
    // The classification is a mark, not a word in the sentence: the facts run stays text and the
    // rating sits next to it as the one stamp the app uses everywhere.
    val facts=titleFactsLine(media.year,runtime?:seasons,null,status)
    val reduced = LocalReducedMotion.current
    Column(modifier.fillMaxWidth().animateContentSize(if (reduced) snap() else tween(StakMotion.Standard, easing = StakMotion.Ease)).testTag("title-metadata"),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){
        if(media.genres.isNotEmpty())Text(media.genres.take(3).joinToString(" · "),Modifier.testTag("title-genres"),fontFamily=TextFont,fontSize=11.sp,lineHeight=19.sp,color=StakTextMuted,maxLines=2,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center)
        Column(Modifier.fillMaxWidth().testTag("title-facts"),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(9.dp)){
            if(facts.isNotBlank()||certification!=null)Row(Modifier.testTag("title-facts-line"),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
                if(facts.isNotBlank())Text(facts,fontFamily=TextFont,fontSize=11.5.sp,lineHeight=20.sp,color=StakTextSoft,textAlign=TextAlign.Center)
                app.stak.nativeapp.ui.components.StakRatingBadge(certification,size=10.sp)
            }
            // The rating slot keeps its height before the scores arrive, so the hero
            // does not grow under the reader once the metadata lands.
            Row(Modifier.heightIn(min=20.dp).testTag("title-rating-slot"),verticalAlignment=Alignment.CenterVertically){
                androidx.compose.animation.AnimatedVisibility(details!=null,
                    enter=if(reduced) androidx.compose.animation.EnterTransition.None else androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(StakMotion.Standard)),
                    exit=if(reduced) androidx.compose.animation.ExitTransition.None else androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(StakMotion.Quick))){
                    details?.let{TitleScoreRow(it,ratingsLoading)}
                }
            }
        }
    }
}
