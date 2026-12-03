package pe.pickadeli.tracking

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

/**
 * La UI va siempre en español de Perú (sección 2), aunque el teléfono esté en otro idioma.
 * Así también salen en español los textos de Material y de Compose: el calendario,
 * «No seleccionado» en los chips, etc.
 */
object AppLocale {
    val LOCALE: Locale = Locale.forLanguageTag("es-PE")

    fun wrap(base: Context): Context {
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(LOCALE))
        return base.createConfigurationContext(config)
    }
}
