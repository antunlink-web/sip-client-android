package hr.primelink.sipclient.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) { System("Kao sustav"), Light("Svijetla"), Dark("Tamna") }

/** Postavke aplikacije (lokalno, SharedPreferences). */
object AppSettings {
    private const val PREFS = "sipclient"
    private const val KEY_THEME = "theme"

    private val _theme = MutableStateFlow(ThemeMode.System)
    val theme: StateFlow<ThemeMode> = _theme.asStateFlow()

    private lateinit var appContext: Context

    fun init(ctx: Context) {
        appContext = ctx.applicationContext
        val saved = prefs().getString(KEY_THEME, null)
        _theme.value = ThemeMode.entries.firstOrNull { it.name == saved } ?: ThemeMode.System
    }

    fun setTheme(mode: ThemeMode) {
        _theme.value = mode
        prefs().edit().putString(KEY_THEME, mode.name).apply()
    }

    private fun prefs() = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
