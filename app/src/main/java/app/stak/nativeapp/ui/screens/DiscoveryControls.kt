@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package app.stak.nativeapp.ui.screens
import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.*
import app.stak.nativeapp.ui.theme.*
import coil.compose.AsyncImage
import java.util.Locale
import app.stak.nativeapp.data.catalog.DiscoveryFilters
import app.stak.nativeapp.data.catalog.DiscoveryOption
import app.stak.nativeapp.data.net.text

@Composable
fun DiscoverySelect(label: String, value: String, options: List<Pair<String,String>>, onChange: (String) -> Unit, modifier: Modifier = Modifier, fieldHeight: Int = 48, labelSize: Int = 13, enabled: Boolean = true, accessibilityLabel:String?=null, selectedText:String?=null, classification:Boolean=false) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp)
                    .clickable(enabled = enabled) { open = true }
                    .semantics { contentDescription = accessibilityLabel ?: label.ifBlank { "Sort" }; role=androidx.compose.ui.semantics.Role.Button }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (label.isNotBlank()) Text(
                    label.uppercase(), Modifier.weight(1f),
                    fontFamily = TextFont, fontSize = 8.5.sp, letterSpacing = .9.sp, color = StakTextMuted, maxLines = 1
                ) else Spacer(Modifier.weight(1f))
                if (classification && value.isNotBlank()) CertificationBadge(value)
                else Text(
                    selectedText ?: options.find { it.first == value }?.second ?: value,
                    fontFamily = TextFont, fontSize = 12.sp, color = StakText,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(6.dp))
                Icon(Lucide.ChevronRight, null, tint = StakTextMuted, modifier = Modifier.size(13.dp))
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .08f)))
        }
        GlassDropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 320.dp)) {
            options.forEach { (id,name) -> DropdownMenuItem(text = { if(classification&&id.isNotBlank())CertificationBadge(name) else Text(name, fontFamily = TextFont, fontSize=12.5.sp, color = if (id == value) StakText else StakTextMuted) }, onClick = { open = false; onChange(id) }) }
        }
    }
}

@Composable
fun InlineRetry(message: String, action: String = "Retry", onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(StakSurface.copy(alpha=.55f)).border(1.dp,StakBorderSoft,RoundedCornerShape(12.dp)).padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text(message,fontFamily=TextFont,fontSize=11.5.sp,lineHeight=20.sp,color=StakTextSoft)
        StakButton(action,onClick,compact=true,variant=StakButtonVariant.Ghost)
    }
}
