package com.trinitybytes.minka.features.onboarding.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetupStepTest {
    @Test
    fun `next follows the setup order and ends after Todo listo`() {
        assertEquals(SetupStep.Interests, SetupStep.District.next())
        assertEquals(SetupStep.Notifications, SetupStep.Interests.next())
        assertEquals(SetupStep.AllSet, SetupStep.Notifications.next())
        assertNull(SetupStep.AllSet.next())
    }

    @Test
    fun `previous walks the order back and stops at the district`() {
        assertEquals(SetupStep.Notifications, SetupStep.AllSet.previous())
        assertEquals(SetupStep.Interests, SetupStep.Notifications.previous())
        assertEquals(SetupStep.District, SetupStep.Interests.previous())
        assertNull(SetupStep.District.previous())
    }
}
