package app.sprout.habits

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import app.sprout.habits.widget.WidgetConfig
import java.util.Locale
import kotlinx.coroutines.launch

/** One language Asusual ships: its tag, its name in its own script, and its English name. */
data class Language(val tag: String, val nativeName: String, val englishName: String)

/**
 * The app's own language, separate from the phone's. Android 13+ keeps it per app (the same
 * setting as Settings → App languages); older versions keep it here and apply it to each context.
 * No AppCompat needed.
 */
object AppLanguage {
    /** Keep in step with the values-* folders and `localeFilters` in build.gradle.kts. */
    val LANGUAGES = listOf(
        Language("en", "English", "English"),
        Language("hi", "हिन्दी", "Hindi"),
        Language("es", "Español", "Spanish"),
        Language("de", "Deutsch", "German"),
        Language("fr", "Français", "French"),
        Language("pt-BR", "Português (Brasil)", "Portuguese"),
        Language("ja", "日本語", "Japanese"),
    )

    private const val PREFS = "app_language"
    private const val KEY = "tag"

    /** The chosen language's tag, or null to follow the phone. */
    fun current(context: Context): String? {
        val tag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java).applicationLocales.get(0)?.toLanguageTag()
        } else {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        }
        return tag?.let { match(it)?.tag }
    }

    /** Applies [tag] right away (null = the phone's language) and redraws [activity]. */
    fun set(activity: Activity, tag: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // The system recreates the activity itself.
            activity.getSystemService(LocaleManager::class.java).applicationLocales =
                if (tag == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else {
            activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, tag).commit()
            // The application context serves view models, notifications and widgets.
            apply(activity.applicationContext.resources, tag)
            (activity.application as? AsusualApp)?.let { app -> app.container.appScope.launch { app.container.widgets.updateAll() } }
            activity.recreate()
        }
    }

    /** The phone's own language, for "System default". */
    fun systemLocale(context: Context): Locale =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java).systemLocales.get(0) ?: Locale.getDefault()
        } else {
            Resources.getSystem().configuration.locales.get(0)
        }

    /** Before Android 13: a context in the saved language, for attachBaseContext. */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        val tag = base.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return base
        Locale.setDefault(Locale.forLanguageTag(tag))
        return base.createConfigurationContext(inAppLanguage(base, base.resources.configuration))
    }

    /** [config] in the language Asusual is in. Before Android 13 the phone's configuration doesn't know the one picked here. */
    fun inAppLanguage(context: Context, config: Configuration): Configuration {
        val own = Configuration(config)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return own
        val tag = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return own
        return own.apply { setLocale(Locale.forLanguageTag(tag)) }
    }

    @Suppress("DEPRECATION")
    private fun apply(resources: Resources, tag: String?) {
        val locale = tag?.let(Locale::forLanguageTag) ?: Resources.getSystem().configuration.locales.get(0)
        Locale.setDefault(locale)
        val config = Configuration(resources.configuration).apply { setLocale(locale) }
        resources.updateConfiguration(config, resources.displayMetrics)
        // The system announces its own language changes (AsusualApp.onConfigurationChanged), not this one.
        WidgetConfig.current.value = config
    }

    /** "pt-BR" matches pt-BR, "hi-IN" matches hi. */
    private fun match(tag: String): Language? {
        val locale = Locale.forLanguageTag(tag)
        return LANGUAGES.firstOrNull { it.tag.equals(tag, ignoreCase = true) }
            ?: LANGUAGES.firstOrNull { Locale.forLanguageTag(it.tag).language == locale.language }
    }
}
