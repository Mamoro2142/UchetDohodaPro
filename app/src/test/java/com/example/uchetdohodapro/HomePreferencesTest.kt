package com.example.uchetdohodapro

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HomePreferencesTest {
    @Test fun visibilityAndMotivationPersistAndResetIndependently() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = context.getSharedPreferences("income_display_preferences", Context.MODE_PRIVATE)
        store.edit().clear().commit()
        try {
            val first = IncomePreferences(context)
            assertTrue(HomeBlock.values().all { first.visible(it) })
            assertTrue(first.motivation)
            first.setVisible(HomeBlock.INCOME, false)
            first.setVisible(HomeBlock.AGENCY, false)
            first.setMotivationEnabled(false)
            val restored = IncomePreferences(context)
            assertFalse(restored.visible(HomeBlock.INCOME))
            assertFalse(restored.visible(HomeBlock.AGENCY))
            assertTrue(restored.visible(HomeBlock.SUMMARY))
            assertFalse(restored.motivation)
            restored.resetHome()
            val reset = IncomePreferences(context)
            assertTrue(HomeBlock.values().all { reset.visible(it) })
            assertFalse(reset.motivation)
        } finally { store.edit().clear().commit() }
    }
}
