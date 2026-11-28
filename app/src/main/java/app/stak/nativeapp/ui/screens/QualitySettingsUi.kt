@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.*
import app.stak.nativeapp.ui.components.StakChip
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.net.text
import app.stak.nativeapp.data.rules.WatchModes
import app.stak.nativeapp.data.settings.QualityChoice
import app.stak.nativeapp.data.settings.QualityPresets
import app.stak.nativeapp.data.settings.QualityProfileDocument
import app.stak.nativeapp.data.settings.summary
import app.stak.nativeapp.data.settings.warnings

/**
 * One shared quality editor for series and movies: a preset, a plain-language
 * summary, the essentials, and only then the technical switches. The same
 * component drives both Auto-add sheets so the two can never diverge.
 */
@Composable fun QualitySettingsUi(
    choice: QualityChoice,
    onChange: (QualityChoice) -> Unit,
    kind: String,
    seasons: List<Int> = emptyList(),
    showPresets: Boolean = true,
    showScope: Boolean = true
) {
    val preset = QualityPresets.nameFor(choice)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (showPresets) {
            QLabel("Preset")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                QualityPresets.all.forEach { item ->
                    StakChip(item.name, preset == item.name, { onChange(QualityPresets.apply(item.name, choice)) })
                }
                if (preset == QualityProfileDocument.CUSTOM) StakChip(QualityProfileDocument.CUSTOM, true, {})
            }
            QualityPresets.all.firstOrNull { it.name == preset }?.let {
                Text(it.subtitle, fontFamily = SpaceMonoFont, fontSize=10.5.sp, color = StakTextMuted)
            }
        }

        Text(choice.summary(kind), fontFamily = SpaceMonoFont, fontSize=11.sp, lineHeight = 18.sp, color = StakText)
        choice.warnings().forEach { warning ->
            Text("⚠ $warning", fontFamily = SpaceMonoFont, fontSize=10.5.sp, lineHeight = 16.sp, color = StakAccent)
        }

        QLabel("Resolution")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StakChip("4K only", choice.resolution == WatchModes.RESOLUTION_2160_ONLY, { onChange(choice.copy(resolution = WatchModes.RESOLUTION_2160_ONLY, waitHours = 0)) })
            StakChip("4K preferred", choice.resolution == WatchModes.RESOLUTION_2160_PREFERRED, { onChange(choice.copy(resolution = WatchModes.RESOLUTION_2160_PREFERRED, waitHours = choice.waitHours.takeIf { it > 0 } ?: 72)) })
            StakChip("1080p only", choice.resolution == WatchModes.RESOLUTION_1080_ONLY, { onChange(choice.copy(resolution = WatchModes.RESOLUTION_1080_ONLY, waitHours = 0)) })
        }
        if (choice.resolution == WatchModes.RESOLUTION_2160_PREFERRED) {
            QLabel("If 4K is not cached")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0 to "Accept 1080p now", 24 to "after 1 day", 48 to "after 2 days", 72 to "after 3 days", 168 to "after 1 week").forEach { (hours, label) ->
                    StakChip(label, choice.waitHours == hours, { onChange(choice.copy(waitHours = hours)) })
                }
            }
        }

        QLabel("Release types")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                WatchModes.RELEASE_WEBDL to "WEB-DL · streaming",
                WatchModes.RELEASE_BLURAY to "BluRay · disc",
                WatchModes.RELEASE_REMUX to "Remux · untouched",
                WatchModes.RELEASE_WEBRIP to "WEBRip · re-encoded"
            ).forEach { (type, label) ->
                StakChip(label, type in choice.releases, {
                    onChange(choice.copy(releases = if (type in choice.releases) choice.releases - type else choice.releases + type))
                })
            }
        }

        QLabel("Size limit per ${when(kind){"movie"->"movie";"series"->"episode";else->"release"}}")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StakChip("No limit", choice.maxGb == null, { onChange(choice.copy(maxGb = null)) })
            listOf(4.0, 8.0, 12.0, 20.0, 30.0).forEach { value ->
                StakChip("${value.toInt()} GB", choice.maxGb == value, { onChange(choice.copy(maxGb = value)) })
            }
        }
        Text("HDR/DV releases are larger; a tight cap can remove them from the results.", fontFamily = SpaceMonoFont, fontSize=10.5.sp, lineHeight = 16.sp, color = StakTextMuted)

        QLabel("Audio")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StakChip("Any", choice.language == WatchModes.LANG_ANY, { onChange(choice.copy(language = WatchModes.LANG_ANY)) })
            StakChip("Original", choice.language == WatchModes.LANG_ORIGINAL, { onChange(choice.copy(language = WatchModes.LANG_ORIGINAL)) })
            StakChip("Hungarian preferred", choice.language == WatchModes.LANG_HUN_PREFERRED, { onChange(choice.copy(language = WatchModes.LANG_HUN_PREFERRED)) })
            StakChip("Hungarian required", choice.language == WatchModes.LANG_HUN_MANDATORY, { onChange(choice.copy(language = WatchModes.LANG_HUN_MANDATORY)) })
        }

        QLabel("Dynamic range")
        DynamicRow("HDR", choice.hdr) { onChange(choice.copy(hdr = it)) }
        DynamicRow("Dolby Vision", choice.dv) { onChange(choice.copy(dv = it)) }
        DynamicRow("Atmos", choice.atmos) { onChange(choice.copy(atmos = it)) }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StakChip(if (choice.preferDynamicRange) "DV/HDR beats resolution" else "Resolution first", choice.preferDynamicRange, {
                onChange(choice.copy(preferDynamicRange = !choice.preferDynamicRange))
            })
        }
        Text(
            if (choice.preferDynamicRange) "A 1080p Dolby Vision/HDR release outranks a 4K SDR one."
            else "A 4K SDR release outranks a 1080p Dolby Vision/HDR one.",
            fontFamily = SpaceMonoFont, fontSize=10.5.sp, lineHeight = 16.sp, color = StakTextMuted
        )

        if (showScope && kind != "movie") {
            QLabel("Episodes")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StakChip("All seasons, incl. future", choice.allSeasons, { onChange(choice.copy(allSeasons = true)) })
                StakChip("Selected seasons", !choice.allSeasons, { onChange(choice.copy(allSeasons = false)) })
            }
            if (!choice.allSeasons) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (seasons.filter { it > 0 } + listOf(0)).distinct().sorted().forEach { season ->
                        val label = if (season == 0) "Specials" else "S${season.toString().padStart(2, '0')}"
                        val selected = if (season == 0) choice.includeSpecials else season in choice.seasons
                        StakChip(label, selected, {
                            onChange(
                                if (season == 0) choice.copy(includeSpecials = !choice.includeSpecials)
                                else choice.copy(seasons = if (season in choice.seasons) choice.seasons - season else choice.seasons + season)
                            )
                        })
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StakChip("Only new episodes from now", choice.onlyNew, { onChange(choice.copy(onlyNew = !choice.onlyNew)) })
            }
        }

        QLabel("Check frequency")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(15, 30, 45, 60, 120, 360).forEach { minutes ->
                StakChip(if (minutes >= 60) "${minutes / 60} h" else "$minutes min", choice.checkMinutes == minutes, {
                    onChange(choice.copy(checkMinutes = minutes))
                })
            }
        }
    }
}

@Composable private fun DynamicRow(label: String, value: String, onChange: (String) -> Unit) {
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, fontFamily = SpaceMonoFont, fontSize=11.sp, color = StakText, modifier = Modifier.widthIn(min = 96.dp))
        StakChip("Any", value == WatchModes.MODE_ANY, { onChange(WatchModes.MODE_ANY) })
        StakChip("Prefer", value == WatchModes.MODE_PREFERRED, { onChange(WatchModes.MODE_PREFERRED) })
        StakChip("Require", value == WatchModes.MODE_MANDATORY, { onChange(WatchModes.MODE_MANDATORY) })
    }
}

@Composable internal fun QLabel(text: String) = Text(
    text.uppercase(), fontFamily = SpaceMonoFont, fontSize = 10.sp, letterSpacing = 1.2.sp,
    color = StakTextMuted, modifier = Modifier.padding(top = 8.dp)
)
