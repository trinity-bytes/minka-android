package com.trinitybytes.minka.core.domain

/** A [value] and whether it was read from the device cache because the network was unavailable (Figma 2.05). */
data class Loaded<out T>(
    val value: T,
    val fromCache: Boolean = false,
)
