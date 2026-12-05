package com.example.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EntitlementManagerTest {
    @Test fun everyInstallationHasFullAccessWithoutPurchase() {
        val prefs = ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("entitlement_test_${System.nanoTime()}", Context.MODE_PRIVATE)
        val repository = ScriptRepository(prefs, Moshi.Builder().build())
        val manager = EntitlementManager(prefs, repository)

        assertTrue(manager.isPro.value)
        assertEquals(Int.MAX_VALUE, manager.activeScriptLimit)
        assertTrue(manager.mayEnableAnother())
        manager.setPro(false)
        assertTrue(manager.isPro.value)
    }

    @Test fun moreThanThreeShortcutsRemainEnabled() {
        val prefs = ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("entitlement_test_${System.nanoTime()}", Context.MODE_PRIVATE)
        val repository = ScriptRepository(prefs, Moshi.Builder().build())
        val manager = EntitlementManager(prefs, repository)

        (1..8).forEach { index ->
            repository.upsert(ShortcutScript(
                id = "script-$index",
                name = "Shortcut $index",
                enabled = true,
                triggers = emptyList(),
                actions = listOf(ScriptAction.ToggleFlashlight),
            ))
        }

        manager.enforceLimit()
        assertEquals(8, repository.scripts.value.count { it.enabled })
    }
}
