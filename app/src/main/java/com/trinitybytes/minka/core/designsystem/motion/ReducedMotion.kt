package com.trinitybytes.minka.core.designsystem.motion

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode

/**
 * True when the user turned animations off (`animator_duration_scale == 0`, also what "Remove
 * animations" sets). Provided at the theme root; every motion helper reads it so no screen has to.
 * Tests override it with `CompositionLocalProvider(LocalReducedMotion provides true)`.
 */
val LocalReducedMotion = compositionLocalOf { false }

/** Maps the system `animator_duration_scale` to the reduced-motion flag. */
internal fun isReducedMotion(animatorDurationScale: Float): Boolean = animatorDurationScale <= 0f

/** Observes `Settings.Global.ANIMATOR_DURATION_SCALE` and reports whether motion is reduced. */
@Composable
internal fun rememberSystemReducedMotion(): Boolean {
    if (LocalInspectionMode.current) return false
    val resolver = LocalContext.current.contentResolver
    var reduced by remember { mutableStateOf(readReduced(resolver)) }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reduced = readReduced(resolver)
            }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
        reduced = readReduced(resolver)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return reduced
}

private fun readReduced(resolver: android.content.ContentResolver): Boolean =
    isReducedMotion(Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f))
