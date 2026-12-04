package com.trinitybytes.minka.features.items.infrastructure

import com.trinitybytes.minka.features.onboarding.infrastructure.ProfileDto
import com.trinitybytes.minka.features.onboarding.infrastructure.itemsViewerProfiles
import kotlin.reflect.KSuspendFunction1

/** Adapts the sibling Exchanges harness's callable reference without exposing the DTO in production. */
internal fun ViewerProfiles(profileOf: KSuspendFunction1<String, ProfileDto>): ViewerProfiles =
    itemsViewerProfiles(profileOf)
