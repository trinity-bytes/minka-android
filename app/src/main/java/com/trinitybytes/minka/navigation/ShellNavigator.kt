package com.trinitybytes.minka.navigation

import androidx.navigation3.runtime.NavKey

/**
 * What a feature screen inside the signed-in shell can ask the shell to do. Feature entry functions
 * receive it, so later features add destinations without editing [MinkaShell].
 */
interface ShellNavigator {
    /** Pushes [key] onto the back stack of the selected tab (detail, owner profile). */
    fun open(key: NavKey)

    /** Pops the selected tab's back stack; on a tab root it returns to Inicio. */
    fun back()

    /** Switches to Buscar and asks its field to take focus (Figma 2.02, audit finding 16). */
    fun openSearch()

    /** Opens Publicar full screen, resuming [draftId] when given (Perfil › Mis publicaciones). */
    fun publish(draftId: String? = null)

    /** Replaces the top of the selected tab's back stack with [key] (6.03 replaces 6.01). */
    fun replace(key: NavKey)

    /**
     * Switches to Intercambios with its back stack reset to the list plus [above] when given, so back lands on
     * the list ("Ir al intercambio" in 6.03), and hands [request] to the list (6.26, 6.27).
     */
    fun showExchanges(request: ExchangesRequest? = null, above: NavKey? = null)
}
