package org.fossify.gallery.next.backup

import android.content.Context
import android.content.res.Configuration
import java.util.Locale
import org.fossify.gallery.next.userdata.AppLanguage
import org.fossify.gallery.next.userdata.AppSettingsFile
import org.fossify.gallery.next.userdata.resolvedLanguage

fun Context.wrapAppLanguage(settings: AppSettingsFile): Context {
    if (settings.resolvedLanguage() != AppLanguage.Zh) return this
    val config = Configuration(resources.configuration)
    val locale = Locale.SIMPLIFIED_CHINESE
    config.setLocale(locale)
    config.setLayoutDirection(locale)
    return createConfigurationContext(config)
}
