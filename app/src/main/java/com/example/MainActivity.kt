package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.AppLanguageMode
import com.example.core.common.ProvideMomentaLocale
import com.example.core.designsystem.MomentaTheme
import com.example.core.designsystem.ThemeMode
import com.example.core.designsystem.resolveIsDark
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
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var pendingDeepLinkTarget by mutableStateOf<com.example.core.common.MomentaDeepLinkTarget?>(null)
    private lateinit var container: MomentaContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI or ViewModels.
        configureAppCheck(this, intent)

        // Initial edge-to-edge configuration (refined reactively once themeMode loads).
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        )

        extractDeepLink(intent)
        com.example.core.firebase.FcmTokenManager.ensureNotificationChannels(applicationContext)
        container = MomentaContainer(applicationContext)

        setContent {
            val scope = rememberCoroutineScope()
            val context = LocalContext.current
            val credentialManager = remember { CredentialManager.create(context) }

            val languageMode by container.preferences.languageMode.collectAsStateWithLifecycle(initialValue = AppLanguageMode.AUTO)
            val themeMode by container.preferences.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val systemLocale = remember { Locale.getDefault() }
            val activeLanguage = remember(languageMode, systemLocale) { languageMode.resolve(systemLocale) }
            val isDark = resolveIsDark(themeMode, isSystemInDarkTheme())

            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

            // Keep system status/navigation bars aligned with selected Light/Dark theme.
            DisposableEffect(isDark) {
                val barStyle = if (isDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
                onDispose {}
            }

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

            ProvideMomentaLocale(language = activeLanguage) {
                MomentaTheme(isArabic = activeLanguage.isArabic, darkTheme = isDark) {
                    val user = currentUser
                    if (user == null) {
                        AuthWelcomeScreen(
                            language = activeLanguage,
                            languageMode = languageMode,
                            onSelectLanguageMode = { mode ->
                                scope.launch { container.preferences.setLanguageMode(mode) }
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
                                language = activeLanguage,
                                languageMode = languageMode,
                                themeMode = themeMode,
                                pendingDeepLinkTarget = pendingDeepLinkTarget,
                                onDeepLinkConsumed = { pendingDeepLinkTarget = null },
                                onLanguageModeChange = { mode ->
                                    scope.launch { container.preferences.setLanguageMode(mode) }
                                },
                                onThemeModeChange = { mode ->
                                    scope.launch { container.preferences.setThemeMode(mode) }
                                },
                                onSignOut = {
                                    signOutUser(credentialManager, scope, applicationContext) {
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

    override fun onStart() {
        super.onStart()
        com.example.core.firebase.ActiveChatTracker.setAppForeground(true)
        if (::container.isInitialized) {
            container.updateManager.onAppForegrounded()
        }
    }

    override fun onStop() {
        com.example.core.firebase.ActiveChatTracker.setAppForeground(false)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        com.example.core.firebase.ActiveChatTracker.setAppForeground(true)
        if (::container.isInitialized) {
            container.updateManager.refreshPermissionSnapshot()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractDeepLink(intent)
    }

    private fun extractDeepLink(intent: Intent?) {
        if (intent == null) return
        val data = intent.data
        if (data != null) {
            val extracted = com.example.core.common.extractDeepLinkTarget(
                scheme = data.scheme,
                host = data.host,
                pathSegments = data.pathSegments,
                expectedHost = BuildConfig.APP_LINKS_HOST
            )
            if (extracted != null) {
                pendingDeepLinkTarget = extracted
                return
            }
        }
        // Fallback for killed/background system-tray FCM notification taps where Android delivers data extras
        val safeRegex = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
        val convExtra = intent.getStringExtra("conversationId")?.trim()?.takeIf { safeRegex.matches(it) }
        if (convExtra != null) {
            pendingDeepLinkTarget = com.example.core.common.MomentaDeepLinkTarget.ConversationTarget(convExtra)
            return
        }
        val momentExtra = intent.getStringExtra("momentId")?.trim()?.takeIf { safeRegex.matches(it) }
        if (momentExtra != null) {
            pendingDeepLinkTarget = com.example.core.common.MomentaDeepLinkTarget.MomentTarget(momentExtra)
        }
    }
}
