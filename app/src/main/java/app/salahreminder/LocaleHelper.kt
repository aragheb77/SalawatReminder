package app.salahreminder

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import java.util.Locale

/** In-app language choice: "system" (follow phone), "en" or "ar". Applied to UI text, RTL layout and notifications. */
object LocaleHelper {
    fun get(c: Context): String = c.getSharedPreferences("ui", Context.MODE_PRIVATE).getString("lang", "system") ?: "system"
    fun set(c: Context, v: String) { c.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putString("lang", v).commit() }

    fun wrap(c: Context): Context {
        val l = when (get(c)) { "en" -> Locale.forLanguageTag("en"); "ar" -> Locale.forLanguageTag("ar"); else -> null }
        if (l == null) { Locale.setDefault(Resources.getSystem().configuration.locales[0]); return c }
        Locale.setDefault(l)
        val cfg = Configuration(c.resources.configuration)
        cfg.setLocale(l); cfg.setLayoutDirection(l)
        return c.createConfigurationContext(cfg)
    }
}
