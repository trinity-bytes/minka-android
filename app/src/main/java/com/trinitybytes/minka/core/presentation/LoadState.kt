package com.trinitybytes.minka.core.presentation

/** Why a screen could not load what it shows; the screen picks the page that fits each one. */
enum class LoadFailure {
    /** The thing asked for does not exist or is not visible to the viewer. */
    NotFound,

    /** There is no network; a cached copy, if any, is what the screen keeps showing. */
    Offline,

    Unexpected,
}

/** Where a screen's load stands: one value, so a screen cannot be offline and failed or loading and failed at once. */
sealed interface LoadState {
    /** Nothing arrived yet. */
    data object Loading : LoadState

    /** The data is on screen; [fromCache] when it came from the device because the network was unavailable. */
    data class Content(val fromCache: Boolean = false) : LoadState

    data class Failed(val failure: LoadFailure) : LoadState

    val isLoading: Boolean get() = this is Loading

    /** The viewer is offline: a cached copy is shown or the load failed for lack of network. */
    val isOffline: Boolean get() = (this is Content && fromCache) || (this is Failed && failure == LoadFailure.Offline)

    val failedWith: LoadFailure? get() = (this as? Failed)?.failure

    /**
     * The state a new attempt starts from: it keeps loading while nothing arrived, and otherwise drops the
     * failure but remembers whether the viewer was offline.
     */
    fun restarted(): LoadState = if (this is Loading) this else Content(fromCache = isOffline)
}
