package com.hotaro.mascot.ui.theme

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.hotaro.mascot.data.UserPreferencesRepository

enum class NavBarStyle {
    DEFAULT,
    GLASS,
    FLOATING,
    CLASSIC
}

object ThemeManager {
    private const val PREFS_NAME = "strict_clock_prefs"
    private const val KEY_NAVBAR_STYLE = "nav_bar_style"

    private var repository: UserPreferencesRepository? = null
    private var scope: CoroutineScope? = null

    private val _navBarStyle = MutableStateFlow(NavBarStyle.FLOATING)
    val navBarStyle: StateFlow<NavBarStyle> = _navBarStyle.asStateFlow()

    fun initNavBarStyle(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val styleStr = prefs.getString(KEY_NAVBAR_STYLE, NavBarStyle.FLOATING.name)
        _navBarStyle.value = runCatching {
            NavBarStyle.valueOf(styleStr ?: NavBarStyle.FLOATING.name)
        }.getOrDefault(NavBarStyle.FLOATING)
    }

    fun setNavBarStyle(context: Context, style: NavBarStyle) {
        _navBarStyle.value = style
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_NAVBAR_STYLE, style.name)
            .apply()
    }

    fun initialize(repo: UserPreferencesRepository, coroutineScope: CoroutineScope) {
        repository = repo
        scope = coroutineScope
        coroutineScope.launch {
            repo.activeSchemeFlow.collect { _activeScheme.value = it }
        }
        coroutineScope.launch {
            repo.themeModeFlow.collect { _themeMode.value = it }
        }
        coroutineScope.launch {
            repo.isAmoledFlow.collect { _isAmoled.value = it }
        }
    }
    private val _isAmoled = MutableStateFlow(false)
    val isAmoled: StateFlow<Boolean> = _isAmoled.asStateFlow()

    private val _activeScheme = MutableStateFlow("Dynamic")
    val activeScheme: StateFlow<String> = _activeScheme.asStateFlow()

    private val _themeMode = MutableStateFlow("System")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    fun setAmoled(value: Boolean) {
        _isAmoled.value = value
        scope?.launch { repository?.saveIsAmoled(value) }
    }

    fun setScheme(scheme: String) {
        _activeScheme.value = scheme
        scope?.launch { repository?.saveActiveScheme(scheme) }
    }

    fun setThemeMode(mode: String) {
        _themeMode.value = mode
        scope?.launch { repository?.saveThemeMode(mode) }
        if (mode == "Light" && _isAmoled.value) {
            setAmoled(false)
        }
    }

    private val _aiStatus = MutableStateFlow("Checking...")
    val aiStatus: StateFlow<String> = _aiStatus.asStateFlow()

    fun checkAiStatus(context: android.content.Context) {
        try {
            val hasModel = context.assets.list("")?.contains("mobilenet_v1.tflite") == true
            _aiStatus.value = if (hasModel) "Ready and Verified (Offline)" else "Model Not Found"
        } catch (e: Exception) {
            _aiStatus.value = "Error checking AI"
        }
    }
}
