package com.example.data.preferences

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ThemePreference(val label: String) {
    SYSTEM("Auto"),
    DARK("Dark"),
    LIGHT("Light");

    companion object {
        fun fromRaw(raw: String?): ThemePreference =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

data class AppPreferences(
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val showFnoActivities: Boolean = true,
    val fnoBenchmarkSymbol: String = "NIFTY"
)

class AppPreferencesRepository(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _preferences = MutableStateFlow(loadInitial())
    val preferences: StateFlow<AppPreferences> = _preferences.asStateFlow()

    private fun loadInitial(): AppPreferences {
        return AppPreferences(
            themePreference = ThemePreference.fromRaw(prefs.getString(KEY_THEME_PREF, null)),
            showFnoActivities = prefs.getBoolean(KEY_SHOW_FNO, true),
            fnoBenchmarkSymbol = prefs.getString(KEY_FNO_BENCHMARK, "NIFTY") ?: "NIFTY"
        )
    }

    fun setThemePreference(preference: ThemePreference) {
        prefs.edit().putString(KEY_THEME_PREF, preference.name).apply()
        _preferences.update { it.copy(themePreference = preference) }
    }

    fun toggleDarkLight(currentlyDark: Boolean) {
        val next = if (currentlyDark) ThemePreference.LIGHT else ThemePreference.DARK
        setThemePreference(next)
    }

    fun setShowFnoActivities(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_FNO, show).apply()
        _preferences.update { it.copy(showFnoActivities = show) }
    }

    fun setFnoBenchmark(symbol: String) {
        val normalized = if (symbol.equals("BANKNIFTY", ignoreCase = true)) "BANKNIFTY" else "NIFTY"
        prefs.edit().putString(KEY_FNO_BENCHMARK, normalized).apply()
        _preferences.update { it.copy(fnoBenchmarkSymbol = normalized) }
    }

    companion object {
        private const val PREFS_NAME = "mymarketscene_prefs"
        private const val KEY_THEME_PREF = "theme_preference"
        private const val KEY_SHOW_FNO = "show_fno_activities"
        private const val KEY_FNO_BENCHMARK = "fno_benchmark_symbol"

        @Volatile
        private var instance: AppPreferencesRepository? = null

        fun getInstance(context: Context): AppPreferencesRepository {
            return instance ?: synchronized(this) {
                instance ?: AppPreferencesRepository(context.applicationContext).also {
                    instance = it
                }
            }
        }
    }
}
