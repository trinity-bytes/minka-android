package com.trinitybytes.minka.features.onboarding.infrastructure

import com.trinitybytes.minka.core.network.DEMO_USER_ID
import com.trinitybytes.minka.core.network.InMemoryMockStorage
import com.trinitybytes.minka.core.network.MockSessions
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ViewerProfilesBindingTest {
    @Test fun `items receives just the personalization fields from onboarding`() = runTest {
        val server = MockProfileServer(InMemoryMockStorage(), MockSessions { it })
        val profiles = OnboardingModule.provideViewerProfiles(server)
        val profile = profiles.of(DEMO_USER_ID)
        assertEquals("Miraflores", profile.districtName)
        assertEquals(listOf("hogar", "libros", "plantas"), profile.interestIds)
        assertEquals(null, profiles.of("new-viewer").districtName)
        assertEquals(emptyList<String>(), profiles.of("new-viewer").interestIds)
        assertEquals(0.0, checkNotNull(profiles.distanceKm(profile.districtName, "Miraflores")), 0.001)
        assertEquals(null, profiles.distanceKm(null, "Miraflores"))
    }
}
