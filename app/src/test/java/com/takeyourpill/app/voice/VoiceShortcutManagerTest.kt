package com.takeyourpill.app.voice

import android.content.Context
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VoiceShortcutManagerTest {

    @Test
    fun syncDynamicShortcutsPublishesAndRemovesLogDoseShortcut() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        VoiceShortcutManager.syncDynamicShortcuts(context, enabled = true)
        val afterEnable = ShortcutManagerCompat.getDynamicShortcuts(context)
        assertTrue(afterEnable.any { it.id == VoiceShortcutManager.SHORTCUT_ID_LOG_DOSE })

        VoiceShortcutManager.reportDoseLoggedShortcutUsed(context)

        VoiceShortcutManager.syncDynamicShortcuts(context, enabled = false)
        val afterDisable = ShortcutManagerCompat.getDynamicShortcuts(context)
        assertFalse(afterDisable.any { it.id == VoiceShortcutManager.SHORTCUT_ID_LOG_DOSE })
    }
}
