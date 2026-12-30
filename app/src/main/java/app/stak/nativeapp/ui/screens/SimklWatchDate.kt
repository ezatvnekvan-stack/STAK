package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.simkl.SIMKL_UNKNOWN_DATE_MS
import app.stak.nativeapp.data.simkl.SimklTime
import app.stak.nativeapp.data.simkl.watchDateAllowed
import app.stak.nativeapp.data.simkl.watchDateMillis
import app.stak.nativeapp.data.simkl.watchDateOf
import app.stak.nativeapp.ui.components.Haptic
import app.stak.nativeapp.ui.components.LocalReducedMotion
import app.stak.nativeapp.ui.components.PopupCard
import app.stak.nativeapp.ui.components.StakButton
import app.stak.nativeapp.ui.components.StakButtonVariant
import app.stak.nativeapp.ui.components.StakChip
import app.stak.nativeapp.ui.components.StakIconButton
import app.stak.nativeapp.ui.components.premiumEntrance
import app.stak.nativeapp.ui.components.stakHaptic
import app.stak.nativeapp.ui.theme.DisplayFont
import app.stak.nativeapp.ui.theme.Lucide
import app.stak.nativeapp.ui.theme.StakAccent
import app.stak.nativeapp.ui.theme.StakOnAccent
import app.stak.nativeapp.ui.theme.StakSurface
import app.stak.nativeapp.ui.theme.StakText
import app.stak.nativeapp.ui.theme.StakTextFaint
import app.stak.nativeapp.ui.theme.StakTextMuted
import app.stak.nativeapp.ui.theme.StakTextSoft
import app.stak.nativeapp.ui.theme.TextFont
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * The one watch-date sheet: choose the day a movie/episode/season/show was watched before the
 * write lands on Simkl. Today is preselected; future days and the "not sure" placeholder (Simkl's
 * "very long time ago" date) stay explicit. The same sheet edits an existing watch date.
 */
@Composable
internal fun WatchDateDialog(
    title: String,
    subject: String?,
    initialDateMillis: Long?,
    allowUnknown: Boolean,
    confirmLabel: String = "Mark watched",
    onDismiss: () -> Unit,
    onConfirm: (Long?) -> Unit,
    onUnwatch: (() -> Unit)? = null,
    unwatchLabel: String = "Mark unwatched",
) {
    val today = remember { LocalDate.now() }
    val view = LocalView.current
    val startDay = remember(initialDateMillis) { watchDateOf(initialDateMillis) ?: today }
    var selected by remember(initialDateMillis) { mutableStateOf(startDay) }
    var unknown by remember(initialDateMillis) {
        mutableStateOf(allowUnknown && initialDateMillis != null && SimklTime.isUnknown(initialDateMillis))
    }
    var month by remember(initialDateMillis) { mutableStateOf(YearMonth.from(startDay)) }
    val monthTitle = remember(month) { month.atDay(1).format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)).uppercase(Locale.US) }
    fun pick(day: LocalDate) {
        if (!watchDateAllowed(day, today)) return
        view.stakHaptic(Haptic.Tap)
        selected = day
        unknown = false
        month = YearMonth.from(day)
    }
    PopupCard(onDismiss = onDismiss) {
        Column(
            Modifier.fillMaxWidth().premiumEntrance().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = StakText)
            subject?.takeIf { it.isNotBlank() }?.let { line ->
                Text(line, fontFamily = TextFont, fontSize = 10.5.sp, lineHeight = 15.sp, color = StakTextMuted, maxLines = 2)
            }
            // The chosen day is the hero of the sheet: one large display date plus its weekday.
            val chosenLabel = if (unknown) "NOT SURE" else selected.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)).uppercase(Locale.US)
            val chosenWeekday = if (unknown) "VERY LONG TIME AGO" else selected.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US).uppercase(Locale.US)
            Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                Text(chosenLabel, fontFamily = DisplayFont, fontWeight = FontWeight.Black, fontSize = 24.sp, lineHeight = 29.sp, color = if (unknown) StakTextMuted else StakText)
                Text(chosenWeekday, fontFamily = TextFont, fontSize = 9.sp, letterSpacing = 1.sp, color = StakTextMuted)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StakChip("Yesterday", selected == today.minusDays(1) && !unknown, { pick(today.minusDays(1)) })
                StakChip("Today", selected == today && !unknown, { pick(today) })
                if (allowUnknown) StakChip("Not sure", unknown, { view.stakHaptic(Haptic.Toggle); unknown = true })
            }
            Column(Modifier.fillMaxWidth().alpha(if (unknown) .45f else 1f)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    StakIconButton({ month = month.minusMonths(1) }) {
                        Icon(Lucide.ChevronRight, "Previous month", tint = StakText, modifier = Modifier.size(16.dp).rotate(180f))
                    }
                    Text(monthTitle, Modifier.weight(1f), fontFamily = TextFont, fontSize = 10.sp, letterSpacing = .9.sp, color = StakText, textAlign = TextAlign.Center)
                    StakIconButton({ if (month < YearMonth.from(today)) month = month.plusMonths(1) }, Modifier.alpha(if (month < YearMonth.from(today)) 1f else .3f)) {
                        Icon(Lucide.ChevronRight, "Next month", tint = StakText, modifier = Modifier.size(16.dp))
                    }
                }
                val cells = remember(month) {
                    val leading = month.atDay(1).dayOfWeek.value - 1
                    val days = (1..month.lengthOfMonth()).map { month.atDay(it) }
                    List(leading) { null } + days
                }
                Row(Modifier.fillMaxWidth()) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEach { label ->
                        Text(label, Modifier.weight(1f), fontFamily = TextFont, fontSize = 8.sp, color = StakTextFaint, textAlign = TextAlign.Center)
                    }
                }
                Spacer(Modifier.height(2.dp))
                cells.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        week.forEach { day ->
                            Box(Modifier.weight(1f).height(38.dp), contentAlignment = Alignment.Center) {
                                if (day != null) {
                                    val allowed = watchDateAllowed(day, today)
                                    val active = !unknown && day == selected
                                    val isToday = day == today
                                    val shape = CircleShape
                                    Box(
                                        Modifier.size(34.dp).clip(shape)
                                            .background(if (active) StakAccent else Color.Transparent)
                                            .then(
                                                when {
                                                    active -> Modifier
                                                    isToday -> Modifier.border(1.dp, StakAccent.copy(alpha = .65f), shape)
                                                    else -> Modifier
                                                }
                                            )
                                            .clickable(enabled = allowed, role = Role.Button) { pick(day) }
                                            .semantics {
                                                contentDescription = day.format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.US))
                                                stateDescription = when {
                                                    active -> "Selected"
                                                    !allowed -> "Future date"
                                                    else -> "Not selected"
                                                }
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            "${day.dayOfMonth}",
                                            fontFamily = TextFont, fontWeight = if (active || isToday) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 11.sp,
                                            color = when {
                                                active -> StakOnAccent
                                                !allowed -> StakTextFaint.copy(alpha = .35f)
                                                isToday -> StakAccent
                                                else -> StakTextSoft
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        repeat(7 - week.size) { Spacer(Modifier.weight(1f).height(38.dp)) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StakButton("Cancel", onDismiss, compact = true, modifier = Modifier.weight(1f), variant = StakButtonVariant.Outlined)
                StakButton(
                    confirmLabel,
                    {
                        view.stakHaptic(Haptic.Confirm)
                        onConfirm(if (unknown) SIMKL_UNKNOWN_DATE_MS else watchDateMillis(selected))
                    },
                    compact = true, modifier = Modifier.weight(1f), variant = StakButtonVariant.Primary,
                )
            }
            if (onUnwatch != null) {
                StakButton(
                    unwatchLabel,
                    { view.stakHaptic(Haptic.Toggle); onUnwatch() },
                    compact = true, modifier = Modifier.fillMaxWidth(), variant = StakButtonVariant.Destructive,
                )
            }
        }
    }
}

/** Human label for a stored watch date; the Simkl placeholder gets its own wording. */
internal fun watchDateMeta(ms: Long?): String? = when {
    ms == null -> null
    SimklTime.isUnknown(ms) -> "VERY LONG AGO"
    else -> watchDateOf(ms)?.format(DateTimeFormatter.ofPattern("d MMM", Locale.US))?.uppercase(Locale.US)
}
