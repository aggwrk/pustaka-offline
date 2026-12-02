package id.pustaka.offline.data.local

import android.content.Context
import id.pustaka.offline.data.local.model.ReaderFont
import id.pustaka.offline.data.local.model.ReaderPrefs
import id.pustaka.offline.data.local.model.ReaderTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ReaderPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("pustaka_reader_prefs", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<ReaderPrefs> = _state.asStateFlow()

    private fun load(): ReaderPrefs {
        val fontSize = prefs.getFloat(KEY_FONT_SIZE, 17f).coerceIn(14f, 24f)
        val themeName = prefs.getString(KEY_THEME, ReaderTheme.SEPIA.name)
        val fontName = prefs.getString(KEY_FONT, ReaderFont.SERIF.name)
        val theme = runCatching { ReaderTheme.valueOf(themeName ?: "") }.getOrDefault(ReaderTheme.SEPIA)
        val font = runCatching { ReaderFont.valueOf(fontName ?: "") }.getOrDefault(ReaderFont.SERIF)
        return ReaderPrefs(fontSizeSp = fontSize, theme = theme, font = font)
    }

    fun setFontSize(sizeSp: Float) {
        val clamped = sizeSp.coerceIn(14f, 24f)
        prefs.edit().putFloat(KEY_FONT_SIZE, clamped).apply()
        _state.value = _state.value.copy(fontSizeSp = clamped)
    }

    fun setTheme(theme: ReaderTheme) {
        val editor = prefs.edit().putString(KEY_THEME, theme.name)
        if (theme != ReaderTheme.DARK) {
            editor.putString(KEY_LAST_LIGHT_THEME, theme.name)
        }
        editor.apply()
        _state.value = _state.value.copy(theme = theme)
    }

    fun toggleDarkMode() {
        if (_state.value.theme == ReaderTheme.DARK) {
            val restoreName = prefs.getString(KEY_LAST_LIGHT_THEME, ReaderTheme.SEPIA.name)
            val restore = runCatching { ReaderTheme.valueOf(restoreName ?: "") }
                .getOrDefault(ReaderTheme.SEPIA)
                .let { if (it == ReaderTheme.DARK) ReaderTheme.SEPIA else it }
            setTheme(restore)
        } else {
            setTheme(ReaderTheme.DARK)
        }
    }

    fun setFont(font: ReaderFont) {
        prefs.edit().putString(KEY_FONT, font.name).apply()
        _state.value = _state.value.copy(font = font)
    }

    private companion object {
        const val KEY_FONT_SIZE = "font_size_sp"
        const val KEY_THEME = "reader_theme"
        const val KEY_LAST_LIGHT_THEME = "last_light_theme"
        const val KEY_FONT = "reader_font"
    }
}
