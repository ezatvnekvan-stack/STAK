package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.catalog.discoverySorts

@Composable internal fun DiscoverSortMenu(value:String,onSelect:(String)->Unit){
    StakSortAction(value,discoverySorts.filterNot{it.first=="vote_average.desc"},onSelect=onSelect)
}
