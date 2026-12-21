package com.tripcraft.app.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

class UserPreferencesRepository(private val context: Context) {

    companion object {
        val CURRENCY_KEY = stringPreferencesKey("currency_symbol")
        val DARK_MODE_KEY = stringPreferencesKey("dark_mode")
        val SORT_ORDER_KEY = stringPreferencesKey("sort_order")
        val BUDGET_KEY = doublePreferencesKey("trip_budget")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val SELECTED_TRIP_ID = intPreferencesKey("selected_trip_id")
    }

    val currencyFlow: Flow<String> = context.userPreferencesDataStore.data.map { prefs ->
        prefs[CURRENCY_KEY] ?: "EGP"
    }

    val darkModeFlow: Flow<String> = context.userPreferencesDataStore.data.map { prefs ->
        prefs[DARK_MODE_KEY] ?: "System"
    }

    val sortOrderFlow: Flow<String> = context.userPreferencesDataStore.data.map { prefs ->
        prefs[SORT_ORDER_KEY] ?: "Newest First"
    }

    val budgetFlow: Flow<Double> = context.userPreferencesDataStore.data.map { prefs ->
        prefs[BUDGET_KEY] ?: 1000.0
    }

    val geminiApiKeyFlow: Flow<String> = context.userPreferencesDataStore.data.map { prefs ->
        prefs[GEMINI_API_KEY] ?: ""
    }

    val selectedTripIdFlow: Flow<Int> = context.userPreferencesDataStore.data.map { prefs ->
        prefs[SELECTED_TRIP_ID] ?: 0
    }

    suspend fun updateCurrency(currency: String) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[CURRENCY_KEY] = currency
        }
    }

    suspend fun updateDarkMode(mode: String) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[DARK_MODE_KEY] = mode
        }
    }

    suspend fun updateSortOrder(order: String) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[SORT_ORDER_KEY] = order
        }
    }

    suspend fun updateBudget(budget: Double) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[BUDGET_KEY] = budget
        }
    }

    suspend fun updateGeminiApiKey(apiKey: String) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[GEMINI_API_KEY] = apiKey.trim()
        }
    }

    suspend fun updateSelectedTripId(tripId: Int) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[SELECTED_TRIP_ID] = tripId.coerceAtLeast(0)
        }
    }
}
