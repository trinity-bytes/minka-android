package com.trinitybytes.minka.core.presentation

import androidx.lifecycle.SavedStateHandle

/** The enum constant saved under [key] by its name, or null when nothing was saved or the name is unknown. */
inline fun <reified E : Enum<E>> SavedStateHandle.getEnum(key: String): E? =
    get<String>(key)?.let { name -> enumValues<E>().firstOrNull { it.name == name } }
