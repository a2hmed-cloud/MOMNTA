package com.example.core.common

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.LayoutDirection
import java.util.Locale

val LocalAppLanguage = compositionLocalOf { AppLanguage.EN }

/**
 * Wraps the Compose hierarchy with a localized Context and Configuration so that
 * `stringResource(...)` immediately resolves `values/`, `values-ar/`, or `values-ar-rEG/`
 * alongside matching RTL/LTR `LocalLayoutDirection`.
 *
 * Wraps `baseContext` directly (never `createConfigurationContext(...)` as the wrapper base)
 * so Activity-backed lookups (`rememberLauncherForActivityResult`, `BackHandler`,
 * `CredentialManager`, and `startActivity`) keep traversing to the real Activity.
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

    val localizedResourcesContext = remember(baseContext, localizedConfig) {
        baseContext.createConfigurationContext(localizedConfig)
    }

    val localizedContext = remember(baseContext, localizedResourcesContext) {
        object : ContextWrapper(baseContext) {
            override fun getResources(): Resources = localizedResourcesContext.resources
            override fun getAssets(): AssetManager = localizedResourcesContext.assets
            override fun createConfigurationContext(overrideConfiguration: Configuration): Context =
                localizedResourcesContext.createConfigurationContext(overrideConfiguration)
        }
    }

    val baseActivity = remember(baseContext) { baseContext.findBaseActivityContext() }
    val registryOwner = LocalActivityResultRegistryOwner.current
        ?: (baseActivity as? ActivityResultRegistryOwner)
    val backDispatcherOwner = LocalOnBackPressedDispatcherOwner.current
        ?: (baseActivity as? OnBackPressedDispatcherOwner)

    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    SideEffect {
        if (Locale.getDefault() != locale) {
            Locale.setDefault(locale)
        }
    }

    val providers = buildList {
        add(LocalAppLanguage provides language)
        add(LocalConfiguration provides localizedConfig)
        add(LocalResources provides localizedResourcesContext.resources)
        add(LocalContext provides localizedContext)
        add(LocalLayoutDirection provides layoutDirection)
        if (registryOwner != null) {
            add(LocalActivityResultRegistryOwner provides registryOwner)
        }
        if (backDispatcherOwner != null) {
            add(LocalOnBackPressedDispatcherOwner provides backDispatcherOwner)
        }
    }.toTypedArray()

    CompositionLocalProvider(*providers) {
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
