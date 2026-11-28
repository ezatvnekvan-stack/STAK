package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.data.acquisition.SourceSettings
import app.stak.nativeapp.data.net.StreamAddon
import kotlinx.coroutines.CancellationException

/**
 * Everything the Search sources screen shows, without Compose.
 *
 * The screen keeps only the coroutine that runs the write; the state rules live here so they can be
 * tested with a fake [SourceSettings] (see `SourcesPresenterTest`). New screens in this area should
 * follow the same shape instead of holding business state in `remember { mutableStateOf(...) }`.
 */
data class SourcesUiState(
    val torrentio: StreamAddon? = null,
    val saving: Boolean = false,
    val saveFailed: Boolean = false,
    val readFailed: Boolean = false
) {
    val torrentioEnabled: Boolean get() = torrentio?.enabled != false
    val torrentioStatus: String
        get() = if (torrentioEnabled) "Built-in public source · on" else "Built-in public source · off"
    val manifestUrl: String? get() = torrentio?.manifestUrl
    val switchEnabled: Boolean get() = !saving && torrentio != null
}

class SourcesPresenter(private val sources: SourceSettings) {
    fun current(): SourcesUiState = try {
        SourcesUiState(torrentio = sources.torrentio())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        SourcesUiState(readFailed = true)
    }

    /**
     * Persists the switch. Blocking: call it from a background dispatcher. Returns the refreshed
     * state; a refused write is reported through [SourcesUiState.saveFailed] instead of throwing, so
     * the screen never has to guess what to show.
     */
    fun applyTorrentio(enabled: Boolean): SourcesUiState = try {
        sources.setTorrentioEnabled(enabled)
        current()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        current().copy(saveFailed = true)
    }
}
