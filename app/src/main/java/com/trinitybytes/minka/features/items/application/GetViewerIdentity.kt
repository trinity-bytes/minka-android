package com.trinitybytes.minka.features.items.application

import com.trinitybytes.minka.features.auth.application.ObserveSession
import com.trinitybytes.minka.features.onboarding.application.GetSetupSummary
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** Who the signed-in user is for the headers of Inicio and Perfil (Figma 2.01, 11.01). */
data class ViewerIdentity(
    /** Full name from the session; blank when nobody is signed in. */
    val name: String,
    val firstName: String,
    /** Null while unknown; the line is then left out. */
    val district: String?,
)

/** The viewer's name and district, read once from the session and the setup profile. */
class GetViewerIdentity @Inject constructor(
    private val observeSession: ObserveSession,
    private val getSetupSummary: GetSetupSummary,
) {
    suspend operator fun invoke(): ViewerIdentity {
        val name = observeSession().first()?.user?.name.orEmpty()
        val summary = getSetupSummary()
        return ViewerIdentity(name, summary.firstName, summary.districtName)
    }
}
