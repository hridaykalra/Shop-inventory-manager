package com.dukandost.catalogue.domain

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Deliberately memory-only: process restart always returns the app to read-only mode. */
@Singleton
class EditMode @Inject constructor() {
    private val mutableEnabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = mutableEnabled.asStateFlow()

    fun setEnabled(enabled: Boolean) {
        mutableEnabled.value = enabled
    }

    fun requireEnabled() {
        check(mutableEnabled.value) { "Enable Edit Mode before changing the catalogue." }
    }
}
