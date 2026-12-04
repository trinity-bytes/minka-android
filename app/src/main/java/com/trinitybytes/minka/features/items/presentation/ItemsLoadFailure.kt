package com.trinitybytes.minka.features.items.presentation

import com.trinitybytes.minka.core.presentation.LoadFailure
import com.trinitybytes.minka.features.items.domain.ItemsError

/** The one mapping from an items error to what a loading screen tells the viewer. */
fun ItemsError.toLoadFailure(): LoadFailure = when (this) {
    ItemsError.NotFound -> LoadFailure.NotFound
    ItemsError.Offline -> LoadFailure.Offline
    else -> LoadFailure.Unexpected
}
