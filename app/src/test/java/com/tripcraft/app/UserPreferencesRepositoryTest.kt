package com.tripcraft.app

import com.tripcraft.app.data.settings.UserPreferencesRepository
import org.junit.Assert.assertEquals
import org.junit.Test

class UserPreferencesRepositoryTest {

    @Test
    fun testPreferencesKeysDefined() {
        assertEquals("currency_symbol", UserPreferencesRepository.CURRENCY_KEY.name)
        assertEquals("dark_mode", UserPreferencesRepository.DARK_MODE_KEY.name)
        assertEquals("sort_order", UserPreferencesRepository.SORT_ORDER_KEY.name)
        assertEquals("trip_budget", UserPreferencesRepository.BUDGET_KEY.name)
    }
}
