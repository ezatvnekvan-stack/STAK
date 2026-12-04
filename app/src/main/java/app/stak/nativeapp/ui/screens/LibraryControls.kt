package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.library.LibraryFilters
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.net.text

@Composable internal fun LibrarySearch(query:String,onQuery:(String) -> Unit,onFilters:()->Unit,torbox:Boolean=false) {
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
        StakTextField(query,onQuery,if(torbox)"Search names, files or hash" else "Search titles or IMDb ID",Modifier.weight(1f),height=46,leading={Icon(Lucide.Search,null,tint=StakTextMuted,modifier=Modifier.size(16.dp))})
        IconButton(onClick=onFilters,modifier=Modifier.size(44.dp)){Icon(Lucide.Sliders,"Library filters",tint=StakText)}
    }
}

/** The filter sheet as the app's popup card: same surface and entrance as the trailer and Auto-add cards. */
@Composable internal fun LibraryFilterDialog(filters:LibraryFilters,onChange:(LibraryFilters)->Unit,onDismiss:()->Unit,torbox:Boolean=false,libraryName:String?=null,onChooseLibrary:(()->Unit)?=null) {
    PopupCard(onDismiss=onDismiss) {
        Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text("Library filters",Modifier.weight(1f),fontFamily=DisplayFont,fontWeight=FontWeight.Bold,fontSize=16.sp,color=StakText)
                StakIconButton(onDismiss){Icon(Lucide.X,"Close filters",tint=StakText,modifier=Modifier.size(18.dp))}
            }
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(0.dp)) {
                StakChoiceRow(
                    "Sort by", filters.sort,
                    if(torbox)listOf("newest" to "Newest","name" to "Name A–Z","size" to "Largest first") else librarySortOptions,
                    {onChange(filters.copy(sort=it))}
                )
                if(!torbox) {
                    if(onChooseLibrary!=null)StakSheetRow(label="Library",value=libraryName?:"All libraries",onClick=onChooseLibrary)
                    StakChoiceRow(
                        "Watched status", filters.status,
                        listOf("all" to "All titles","unwatched" to "Unwatched","watched" to "Watched","progress" to "In progress"),
                        {onChange(filters.copy(status=it))}
                    )
                    StakChoiceRow(
                        "View", filters.layout,
                        listOf("grid" to "Poster grid","list" to "List"),
                        {onChange(filters.copy(layout=it))}
                    )
                }
            }
            PopupDivider()
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                StakButton("Reset",{onChange(LibraryFilters(sort=if(torbox)"newest" else "name"))},Modifier.weight(1f),compact=true)
                StakButton("Done",onDismiss,Modifier.weight(1f),compact=true)
            }
        }
    }
}
