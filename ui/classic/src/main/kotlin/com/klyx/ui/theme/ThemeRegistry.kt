package com.klyx.ui.theme

import com.klyx.core.App
import com.klyx.core.applicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

object ThemeRegistry {
    private var themeNames: List<String> = emptyList()
    private val cache = mutableMapOf<String, KxTheme>()

    val availableThemeNames: List<String> get() = themeNames

    suspend fun initialize() {
        withContext(Dispatchers.IO) {
            if (themeNames.isNotEmpty()) return@withContext
            val assets = App.global.applicationContext.assets
            themeNames = assets.open("themes/index.txt").bufferedReader().useLines { lines ->
                lines.map(String::trim)
                    .filter(String::isNotEmpty)
                    .toList()
            }
        }
    }

    suspend fun getTheme(name: String): KxTheme? = withContext(Dispatchers.IO) {
        if (name !in themeNames) return@withContext null
        cache[name]?.let { return@withContext it }
        val content = try {
            App.global.applicationContext.assets.open("themes/$name").bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            ensureActive()
            return@withContext null
        }
        val theme = KxTheme.parse(name, content)
        cache[name] = theme
        theme
    }
}
