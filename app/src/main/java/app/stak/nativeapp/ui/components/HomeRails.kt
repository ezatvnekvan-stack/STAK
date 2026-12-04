package app.stak.nativeapp.ui.components

import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Home rails always open on the first card and always land on a card boundary.
 *
 * `rememberLazyListState` is saveable, so a restored task reopened every rail with a pixel offset
 * that is not an item boundary: the first poster sat half off screen with its title cut
 * ("E OLD GRIST MILL"). This state is deliberately not saved, and the snap fling keeps a swipe
 * from stopping between two cards.
 */
@Composable
internal fun rememberRailState(): LazyListState = remember { LazyListState() }

@Composable
internal fun rememberRailFling(state: LazyListState) = rememberSnapFlingBehavior(lazyListState = state)
