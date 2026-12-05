package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Entitlements for this community fork.
 *
 * There is no paid tier here: every feature shipped in this source tree is available without
 * purchase, and shortcuts are not capped. Pro-only upstream implementations that are absent from
 * this repository remain unavailable rather than being represented by non-functional stubs.
 */
class EntitlementManager internal constructor(
    @Suppress("UNUSED_PARAMETER") prefs: SharedPreferences,
    @Suppress("UNUSED_PARAMETER") scriptRepository: ScriptRepository,
    @Suppress("UNUSED_PARAMETER") acceptancePro: Boolean = false,
) {
    companion object {
        // Kept as a compatibility constant for existing UI call sites; this fork has no limit.
        const val FREE_SCRIPT_LIMIT = Int.MAX_VALUE

        @Volatile private var instance: EntitlementManager? = null

        fun getInstance(context: Context): EntitlementManager = instance ?: synchronized(this) {
            instance ?: EntitlementManager(
                context.applicationContext.getSharedPreferences("arda_mapper_prefs", Context.MODE_PRIVATE),
                ScriptRepository.getInstance(context),
            ).also { instance = it }
        }
    }

    private val _isPro = MutableStateFlow(true)
    val isPro: StateFlow<Boolean> = _isPro.asStateFlow()

    val activeScriptLimit: Int
        get() = Int.MAX_VALUE

    /** There is no paid gate or active-shortcut cap in this fork. */
    fun mayEnableAnother(): Boolean = true

    /** Legacy billing callbacks cannot change access in the free-only fork. */
    fun setPro(@Suppress("UNUSED_PARAMETER") pro: Boolean) = Unit

    /** No scripts are paused by entitlement checks. */
    fun enforceLimit() = Unit
}
