package app.stak.nativeapp.ui.screens

/**
 * The Home screen's two small state machines, kept out of the lazy list.
 *
 * `Up next` has four faces (connect, placeholder, rail, nothing) and every shelf row is one of three
 * slots (skeleton, shelf, hidden). The rules are easy to break while editing layout code, so they
 * live here with `HomeStateTest`.
 */
enum class HomeContinueState { Disconnected, Placeholder, Content, Empty }

fun homeContinueState(
    hasItems: Boolean,
    jellyfinConnected: Boolean,
    loading: Boolean,
    hasError: Boolean
): HomeContinueState = when {
    hasItems -> HomeContinueState.Content
    !jellyfinConnected -> HomeContinueState.Disconnected
    loading || !hasError -> HomeContinueState.Placeholder
    else -> HomeContinueState.Empty
}

fun homeContinueText(loading: Boolean): String =
    if (loading) "Loading from Jellyfin…" else "Nothing to resume in Jellyfin."

enum class HomeShelfSlot { Skeleton, Shelf, Hidden }

/**
 * A row is a skeleton only while its first load runs, a shelf when it has content or an error worth
 * retrying, and hidden otherwise. Trakt rows stay hidden until Trakt is configured.
 */
fun homeShelfSlot(
    loading: Boolean,
    hasItems: Boolean,
    hasError: Boolean,
    provider: String?,
    hasTrakt: Boolean
): HomeShelfSlot = when {
    loading && !hasItems && !hasError -> HomeShelfSlot.Skeleton
    (hasTrakt || provider != "Trakt") && (hasItems || hasError) -> HomeShelfSlot.Shelf
    else -> HomeShelfSlot.Hidden
}
