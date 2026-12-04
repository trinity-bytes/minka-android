package com.trinitybytes.minka.core.designsystem.motion

import androidx.compose.ui.text.TextStyle

/** Fixed-width digits, so a changing number does not jitter its neighbors. */
fun TextStyle.tabularNumerals(): TextStyle = copy(fontFeatureSettings = "tnum")
