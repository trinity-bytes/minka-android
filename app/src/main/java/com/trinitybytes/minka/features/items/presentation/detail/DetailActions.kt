package com.trinitybytes.minka.features.items.presentation.detail

/** What the detail screen can ask for; the stateless content composables receive it instead of a ViewModel. */
data class DetailActions(
    val onBack: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onHide: () -> Unit = {},
    val onOpenOwner: (String) -> Unit = {},
    val onPause: () -> Unit = {},
    val onResume: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onConfirmDelete: () -> Unit = {},
    val onDismissDelete: () -> Unit = {},
    val onFindSimilar: () -> Unit = {},
    /** 4.01 "Proponer intercambio": opens 6.01. */
    val onPropose: () -> Unit = {},
    /** 4.10 "Ver tu propuesta": opens the thread of the exchange id. */
    val onViewProposal: (String) -> Unit = {},
    /** 4.03 "Ver las N propuestas": Intercambios filtered by this listing (6.27). */
    val onViewProposals: () -> Unit = {},
)
