package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.AppLanguage
import com.example.core.designsystem.MomentaTheme
import com.example.core.firebase.configureAppCheck
import com.example.data.repository.MomentaContainer
import com.example.data.repository.attemptAutoSignIn
import com.example.data.repository.signOutUser
import com.example.ui.navigation.MomentaAppShell
import com.example.ui.screens.AuthWelcomeScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var pendingMomentId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure Firebase App Check with launch intent before UI or ViewModels.
        configureAppCheck(this, intent)

        // Step 2: Edge-to-edge warm editorial system bar styling.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        extractDeepLink(intent)
        val container = MomentaContainer(applicationContext)

        setContent {
            val scope = rememberCoroutineScope()
            val context = LocalContext.current
            val credentialManager = remember { CredentialManager.create(context) }

            val persistedLang by container.preferences.language.collectAsStateWithLifecycle(initialValue = AppLanguage.EN)
            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
                Firebase.auth.addAuthStateListener(listener)
                onDispose { Firebase.auth.removeAuthStateListener(listener) }
            }

            LaunchedEffect(currentUser?.uid) {
                if (currentUser == null) {
                    attemptAutoSignIn(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                        onUnauthenticated = {},
                        scope = scope
                    )
                } else {
                    com.example.core.firebase.FcmTokenManager.syncCurrentToken(context)
                }
            }

            val layoutDirection = if (persistedLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                MomentaTheme(isArabic = persistedLang == AppLanguage.AR) {
                    val user = currentUser
                    if (user == null) {
                        AuthWelcomeScreen(
                            language = persistedLang,
                            onToggleLanguage = { lang ->
                                scope.launch { container.preferences.setLanguage(lang) }
                            },
                            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
                        )
                    } else {
                        key(user.uid) {
                            MomentaAppShell(
                                currentUserId = user.uid,
                                userEmail = user.email,
                                userDisplayName = user.displayName,
                                container = container,
                                language = persistedLang,
                                pendingDeepLinkMomentId = pendingMomentId,
                                onDeepLinkConsumed = { pendingMomentId = null },
                                onLanguageChange = { lang ->
                                    scope.launch { container.preferences.setLanguage(lang) }
                                },
                                onSignOut = {
                                    signOutUser(credentialManager, scope) {
                                        currentUser = null
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractDeepLink(intent)
    }

    private fun extractDeepLink(intent: Intent?) {
        val data = intent?.data ?: return
        val extracted = com.example.core.common.extractMomentIdFromDeepLinkUri(
            scheme = data.scheme,
            host = data.host,
            pathSegments = data.pathSegments,
            expectedHost = BuildConfig.APP_LINKS_HOST
        )
        if (extracted != null) {
            pendingMomentId = extracted
        }
    }
}
