package com.trinitybytes.minka.features.items.application

import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.auth.application.ObserveSession
import com.trinitybytes.minka.features.onboarding.FakeProfileRepository
import com.trinitybytes.minka.features.onboarding.application.GetSetupSummary
import com.trinitybytes.minka.features.onboarding.domain.ProfileError
import com.trinitybytes.minka.features.onboarding.signedInSessionStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GetViewerIdentityTest {
    private val sessions = signedInSessionStore()
    private val profiles = FakeProfileRepository()
    private val identity = GetViewerIdentity(ObserveSession(sessions), GetSetupSummary(sessions, profiles))

    @Test fun `reads the name from the session and the district from the profile`() = runTest {
        assertEquals(ViewerIdentity(name = "Ana Quispe", firstName = "Ana", district = "Miraflores"), identity())
    }

    @Test fun `without a known district the name is still there`() = runTest {
        profiles.profileAnswer = { Outcome.Failure(ProfileError.Offline) }
        val result = identity()
        assertNull(result.district)
        assertEquals("Ana Quispe", result.name)
    }
}
