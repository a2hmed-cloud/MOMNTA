package com.example.core.common

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import java.util.Locale

val LocalAppLanguage = compositionLocalOf { AppLanguage.EN }

/**
 * Wraps the Compose hierarchy with a localized Context and Configuration so that
 * `stringResource(...)` immediately resolves `values/`, `values-ar/`, or `values-ar-rEG/`
 * alongside matching RTL/LTR `LocalLayoutDirection`.
 */
@Composable
fun ProvideMomentaLocale(
    language: AppLanguage,
    content: @Composable () -> Unit
) {
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val locale = remember(language) { language.toLocale() }

    val localizedConfig = remember(baseConfig, locale) {
        Configuration(baseConfig).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
    }

    val localizedContext = remember(baseContext, localizedConfig) {
        val wrapped = baseContext.createConfigurationContext(localizedConfig)
        // Preserve original ContextWrapper lookup (for Activity / CredentialManager / launchers)
        object : ContextWrapper(wrapped) {
            override fun getSystemService(name: String): Any? =
                baseContext.getSystemService(name) ?: super.getSystemService(name)
        }
    }

    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalAppLanguage provides language,
        LocalConfiguration provides localizedConfig,
        LocalContext provides localizedContext,
        LocalLayoutDirection provides layoutDirection
    ) {
        Locale.setDefault(locale)
        content()
    }
}

/**
 * Resolves the underlying Activity/Context from a localized ContextWrapper if needed.
 */
fun Context.findBaseActivityContext(): Context {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is android.app.Activity) return ctx
        ctx = ctx.baseContext
    }
    return this
}
