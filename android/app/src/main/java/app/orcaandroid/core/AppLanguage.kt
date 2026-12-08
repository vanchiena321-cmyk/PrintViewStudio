// SPDX-License-Identifier: AGPL-3.0-or-later
package app.orcaandroid.core

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/** English is the initial app language, independent of the phone's language.
 * Respect an existing explicit platform app language on Android 13+.
 */
internal object AppLanguage {
    private const val PREFS = "printview_language"
    private const val DEFAULT = "en"
    private val supported = setOf("en", "vi", "de")
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun tag(context: Context): String = prefs(context).getString("language", DEFAULT)
        ?.takeIf { it in supported } ?: DEFAULT

    fun initialize(context: Context) {
        if (Build.VERSION.SDK_INT >= 33) {
            val manager = context.getSystemService(LocaleManager::class.java)
            if (!prefs(context).getBoolean("initialized", false) && manager != null) {
                if (manager.applicationLocales.isEmpty) {
                    manager.applicationLocales = LocaleList.forLanguageTags(tag(context))
                }
                prefs(context).edit().putBoolean("initialized", true).apply()
            }
        } else {
            updateLegacyApplication(context, tag(context))
        }
    }

    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return base
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(Locale.forLanguageTag(tag(base))))
        return base.createConfigurationContext(config)
    }

    @Suppress("DEPRECATION")
    private fun updateLegacyApplication(context: Context, language: String) {
        val resources = context.applicationContext.resources
        val config = Configuration(resources.configuration)
        config.setLocales(LocaleList(Locale.forLanguageTag(language)))
        resources.updateConfiguration(config, resources.displayMetrics)
    }

    fun select(context: Context, language: String) {
        require(language in supported)
        prefs(context).edit().putString("language", language).apply()
        if (Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(LocaleManager::class.java)?.applicationLocales = LocaleList.forLanguageTags(language)
        } else {
            updateLegacyApplication(context, language)
            var current = context
            while (current is ContextWrapper && current !is Activity) {
                val next = current.baseContext
                if (next === current) break
                current = next
            }
            (current as? Activity)?.recreate()
        }
    }
}
