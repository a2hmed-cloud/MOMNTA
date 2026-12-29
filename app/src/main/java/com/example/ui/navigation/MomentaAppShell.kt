package com.example.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.example.core.common.AppLanguage
import com.example.core.common.AppLanguageMode
import com.example.core.common.MomentaDeepLinkTarget
import com.example.core.designsystem.LocalFirestoreMediaLoader
import com.example.core.designsystem.LocalMomentaWindowClass
import com.example.core.designsystem.MomentaColors
import com.example.core.designsystem.MomentaWindowClass
import com.example.core.designsystem.ThemeMode
import com.example.core.firebase.FcmTokenManager
import com.example.data.repository.MomentaContainer
import com.example.domain.model.Moment
import com.example.domain.model.resolveConnectionRelationship
import com.example.ui.screens.ChatsScreen
import com.example.ui.screens.ConnectionsScreen
import com.example.ui.screens.ConversationScreen
import com.example.ui.screens.CreateMomentScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.MomentDetailScreen
import com.example.ui.screens.NotificationPreferencesScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.PulseScreen
import com.example.ui.screens.RippleExplorationScreen
import com.example.ui.screens.RippleViewMode
import com.example.ui.screens.SettingsScreen
import com.example.ui.components.InAppBannerPayload
import com.example.ui.components.InAppNotificationBanner
import com.example.ui.components.selectInAppBannerCandidate
import com.example.ui.screens.UpdateReadyBanner
import com.example.ui.screens.UserProfileScreen
import com.example.ui.screens.launchSafeIntent
import com.example.ui.state.MomentDetailViewModel
import com.example.ui.state.MomentaViewModel
import com.example.ui.state.UiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object NavRoutes {
    const val PULSE = "pulse"
    const val EXPLORE = "explore"
    const val CREATE = "create"
    const val CONNECTIONS = "connections"
    const val CHATS = "chats"
    const val PROFILE = "profile"
    const val USER_PROFILE = "user/{userId}"
    const val MOMENT_DETAIL = "moment/{momentId}"
    const val RIPPLE_EXPLORER = "ripples/{rootMomentId}?focusId={focusId}&mode={mode}"
    const val CONVERSATION = "conversation/{conversationId}"
    const val NOTIFICATIONS = "notifications"
    const val NOTIFICATION_PREFS = "notification_prefs"
    const val SETTINGS = "settings"

    fun userProfile(userId: String) = "user/$userId"
    fun momentDetail(momentId: String) = "moment/$momentId"
    fun conversation(conversationId: String) = "conversation/$conversationId"
    fun rippleExplorer(
        rootMomentId: String,
        focusId: String = rootMomentId,
        mode: RippleViewMode = RippleViewMode.THREAD
    ) = "ripples/$rootMomentId?focusId=$focusId&mode=${mode.name}"
}

private data class TopDestination(
    val route: String,
    val labelEn: String,
    val labelAr: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TOP_DESTINATIONS = listOf(
    TopDestination(NavRoutes.PULSE, "Pulse", "النبض", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    TopDestination(NavRoutes.EXPLORE, "Explore", "استكشف", Icons.Rounded.Explore, Icons.Outlined.Explore),
    TopDestination(NavRoutes.CREATE, "Create", "إنشاء", Icons.Rounded.AddCircle, Icons.Outlined.AddCircleOutline),
    TopDestination(NavRoutes.CONNECTIONS, "Links", "الروابط", Icons.Rounded.People, Icons.Outlined.PeopleOutline),
    TopDestination(NavRoutes.PROFILE, "Profile", "الملف", Icons.Rounded.Person, Icons.Outlined.PersonOutline)
)

private val RAIL_DESTINATIONS = listOf(
    TopDestination(NavRoutes.PULSE, "Pulse", "النبض", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    TopDestination(NavRoutes.EXPLORE, "Explore", "استكشف", Icons.Rounded.Explore, Icons.Outlined.Explore),
    TopDestination(NavRoutes.CREATE, "Create", "إنشاء", Icons.Rounded.AddCircle, Icons.Outlined.AddCircleOutline),
    TopDestination(NavRoutes.CONNECTIONS, "Links", "الروابط", Icons.Rounded.People, Icons.Outlined.PeopleOutline),
    TopDestination(NavRoutes.CHATS, "Chats", "المحادثات", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    TopDestination(NavRoutes.PROFILE, "Profile", "الملف", Icons.Rounded.Person, Icons.Outlined.PersonOutline)
)

@Composable
fun MomentaAppShell(
    currentUserId: String,
    userEmail: String?,
    userDisplayName: String?,
    container: MomentaContainer,
    language: AppLanguage,
    languageMode: AppLanguageMode,
    themeMode: ThemeMode,
    pendingDeepLinkTarget: MomentaDeepLinkTarget?,
    onDeepLinkConsumed: () -> Unit,
    onLanguageModeChange: (AppLanguageMode) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onSignOut: () -> Unit
) {
    val palette = MomentaColors.current
    val vm: MomentaViewModel = viewModel(
        key = currentUserId,
        factory = MomentaViewModel.factory(currentUserId, container)
    )
    val profileUi by vm.profileState.collectAsStateWithLifecycle()
    val privateInfo by vm.privateInfoState.collectAsStateWithLifecycle()
    val pulseState by vm.pulseMoments.collectAsStateWithLifecycle()
    val publicMomentsState by vm.publicMomentsState.collectAsStateWithLifecycle()
    val exploreMomentsState by vm.exploreMomentsState.collectAsStateWithLifecycle()
    val myMomentsState by vm.myMomentsState.collectAsStateWithLifecycle()
    val selectedChannel by vm.selectedChannel.collectAsStateWithLifecycle()
    val exploreQuery by vm.exploreQuery.collectAsStateWithLifecycle()
    val exploreTypeFilter by vm.exploreTypeFilter.collectAsStateWithLifecycle()
    val savedMoments by vm.savedMoments.collectAsStateWithLifecycle()
    val rawNotifications by vm.notifications.collectAsStateWithLifecycle()
    val visibleNotifications by vm.visibleNotifications.collectAsStateWithLifecycle()
    val notificationPrefs by vm.notificationPrefs.collectAsStateWithLifecycle()
    val interestSignals by vm.interestSignals.collectAsStateWithLifecycle()
    val connections by vm.connections.collectAsStateWithLifecycle()
    val blocks by vm.blocks.collectAsStateWithLifecycle()
    val directoryProfiles by vm.directoryProfiles.collectAsStateWithLifecycle()
    val conversations by vm.conversations.collectAsStateWithLifecycle()
    val feedback by vm.feedbackMessage.collectAsStateWithLifecycle()
    val aiSuggestionState by vm.aiSuggestionState.collectAsStateWithLifecycle()
    val pendingChatMessages by vm.pendingChatMessages.collectAsStateWithLifecycle()
    val publicPageSize by vm.publicMomentsPageSize.collectAsStateWithLifecycle()
    val myMomentsPageSize by vm.myMomentsPageSize.collectAsStateWithLifecycle()
    val notificationsPageSize by vm.notificationsPageSize.collectAsStateWithLifecycle()
    val directoryPageSize by vm.directoryPageSize.collectAsStateWithLifecycle()
    val messagePageSizes by vm.messagePageSizes.collectAsStateWithLifecycle()
    val chatAppearance by vm.chatAppearance.collectAsStateWithLifecycle()
    val chatOrganization by vm.chatOrganization.collectAsStateWithLifecycle()
    val chatPreviews by vm.chatPreviews.collectAsStateWithLifecycle()
    val selectedAppIcon by vm.selectedAppIcon.collectAsStateWithLifecycle()
    val updateState by container.updateManager.uiState.collectAsStateWithLifecycle()
    val notifPrompted by container.preferences.notifPermissionPrompted.collectAsStateWithLifecycle(initialValue = true)
    val appContext = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val notifScope = rememberCoroutineScope()
    val startupNotifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            notifScope.launch { FcmTokenManager.syncCurrentToken(appContext) }
        }
    }

    val isArabic = language.isArabic
    val snackbarHostState = remember { SnackbarHostState() }
    val shareableMoments = remember(publicMomentsState, myMomentsState) {
        val pub = (publicMomentsState as? UiState.Success)?.data.orEmpty()
        val mine = (myMomentsState as? UiState.Success)?.data.orEmpty()
        (pub + mine).distinctBy { it.id }
    }
    val unreadMessagesTotal = remember(conversations, currentUserId) {
        conversations.sumOf { it.unreadCountFor(currentUserId) }
    }
    val pendingConnectionRequestsCount = remember(connections, currentUserId) {
        connections.count { it.status == "PENDING" && it.targetId == currentUserId }
    }
    val sessionStartedAtMs = remember(currentUserId) { System.currentTimeMillis() }
    val seenBannerNotifIds = remember(currentUserId) { mutableSetOf<String>() }
    var activeBannerPayload by remember(currentUserId) { mutableStateOf<InAppBannerPayload?>(null) }
    var requestedConnectionsTab by remember { mutableStateOf<Int?>(null) }

    // Lightweight foreground presence heartbeat so senders skip external FCM pushes when user is online in app.
    androidx.compose.runtime.DisposableEffect(currentUserId, lifecycleOwner) {
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            vm.setAppOnlinePresence(true)
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START,
                Lifecycle.Event.ON_RESUME -> vm.setAppOnlinePresence(true)
                Lifecycle.Event.ON_STOP -> vm.setAppOnlinePresence(false)
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            vm.setAppOnlinePresence(false)
        }
    }

    LaunchedEffect(currentUserId) {
        while (true) {
            delay(75_000L)
            if (com.example.core.firebase.ActiveChatTracker.isAppInForeground()) {
                vm.setAppOnlinePresence(true)
            }
        }
    }

    // Trigger in-app top popup banner ONLY for newly arriving MESSAGE (outside active chat) & CONNECTION_REQUEST.
    LaunchedEffect(visibleNotifications, conversations, chatOrganization, chatPreviews) {
        val candidate = selectInAppBannerCandidate(
            notifications = visibleNotifications,
            seenIds = seenBannerNotifIds,
            sessionStartedAtMs = sessionStartedAtMs,
            activeConversationId = com.example.core.firebase.ActiveChatTracker.getActiveConversationId(),
            appInForeground = com.example.core.firebase.ActiveChatTracker.isAppInForeground()
        ) ?: return@LaunchedEffect

        seenBannerNotifIds.add(candidate.id)
        val isMsg = candidate.kind == "MESSAGE"
        val targetConv = if (isMsg) conversations.firstOrNull { it.id == candidate.targetId } else null
        val displayTitle = when {
            isMsg && targetConv != null -> chatOrganization.resolveDisplayTitle(targetConv, currentUserId)
            candidate.actorName.isNotBlank() ->
                chatOrganization.customNicknameForKey(candidate.actorId) ?: candidate.actorName
            else -> candidate.title.ifBlank { if (isArabic) "إشعار جديد" else "New notification" }
        }
        val resolvedPreview = if (isMsg) chatPreviews[candidate.targetId] else null
        val displayBody = when {
            isMsg && resolvedPreview != null && resolvedPreview.messageId == candidate.messageId && resolvedPreview.text.isNotBlank() ->
                resolvedPreview.text
            isMsg && candidate.encrypted == true ->
                if (isArabic) "رسالة جديدة" else "New encrypted message"
            isMsg && candidate.body.isNotBlank() -> candidate.body
            candidate.kind == "CONNECTION_REQUEST" ->
                if (isArabic) "أرسل لك طلب تواصل جديد." else "Sent you a connection request."
            else -> candidate.body
        }
        activeBannerPayload = InAppBannerPayload(
            notification = candidate,
            title = displayTitle,
            body = displayBody
        )
    }

    LaunchedEffect(feedback) {
        val msg = feedback
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            vm.clearFeedback()
        }
    }

    val loadedProfile = (profileUi as? UiState.Success)?.data
    if (profileUi is UiState.Success && (loadedProfile == null || !loadedProfile.onboardingComplete)) {
        OnboardingScreen(
            initialDisplayName = userDisplayName.orEmpty(),
            initialEmail = userEmail,
            currentLanguage = language,
            languageMode = languageMode,
            onLanguageModeChange = { mode ->
                onLanguageModeChange(mode)
                vm.setLanguageMode(mode)
            },
            onComplete = { display, pseudo, bio, lang, interests ->
                vm.completeOnboarding(
                    displayName = display,
                    pseudonym = pseudo,
                    bio = bio,
                    language = lang,
                    interests = interests,
                    email = userEmail,
                    realName = userDisplayName,
                    onDone = {}
                )
            }
        )
        return
    }

    LaunchedEffect(currentUserId, notifPrompted, loadedProfile?.onboardingComplete) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            loadedProfile?.onboardingComplete == true &&
            !notifPrompted &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            container.preferences.setNotifPermissionPrompted(true)
            startupNotifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    var pendingRemixOrigin by remember { mutableStateOf<Moment?>(null) }
    var splitConversationId by remember { mutableStateOf<String?>(null) }
    val openUserProfile: (String) -> Unit = { uid ->
        navigateToUserProfileSafely(navController, currentUserId, uid)
    }

    LaunchedEffect(pendingDeepLinkTarget) {
        when (val target = pendingDeepLinkTarget) {
            is MomentaDeepLinkTarget.MomentTarget -> {
                navigateToMomentSafely(navController, target.momentId)
                onDeepLinkConsumed()
            }
            is MomentaDeepLinkTarget.ConversationTarget -> {
                navigateToConversationSafely(navController, target.conversationId)
                onDeepLinkConsumed()
            }
            null -> {}
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val windowClass = MomentaWindowClass.fromWidth(maxWidth)
        val useRail = windowClass != MomentaWindowClass.COMPACT
        val showChrome = currentRoute in TOP_DESTINATIONS.map { it.route } ||
            (useRail && currentRoute == NavRoutes.CHATS)

        CompositionLocalProvider(
            LocalFirestoreMediaLoader provides container.mediaStorageRepository,
            LocalMomentaWindowClass provides windowClass
        ) {
            Scaffold(
                containerColor = palette.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
                bottomBar = {
                    if (showChrome && !useRail) {
                        Column {
                            HorizontalDivider(color = palette.border, thickness = 0.5.dp)
                            NavigationBar(
                                containerColor = palette.surface,
                                contentColor = palette.primaryText,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                TOP_DESTINATIONS.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            if (dest.route == NavRoutes.CREATE) pendingRemixOrigin = null
                                            navController.navigate(dest.route) {
                                                popUpTo(NavRoutes.PULSE) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = {
                                            if (dest.route == NavRoutes.CONNECTIONS && pendingConnectionRequestsCount > 0) {
                                                BadgedBox(badge = { Badge(containerColor = palette.mutedPurple) { Text(pendingConnectionRequestsCount.coerceAtMost(99).toString()) } }) {
                                                    Icon(
                                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                        contentDescription = if (isArabic) dest.labelAr else dest.labelEn
                                                    )
                                                }
                                            } else {
                                                Icon(
                                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = if (isArabic) dest.labelAr else dest.labelEn
                                                )
                                            }
                                        },
                                        label = { Text(if (isArabic) dest.labelAr else dest.labelEn) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = palette.primaryText,
                                            selectedTextColor = palette.primaryText,
                                            indicatorColor = palette.mutedPurple.copy(alpha = 0.25f),
                                            unselectedIconColor = palette.secondaryText,
                                            unselectedTextColor = palette.secondaryText
                                        ),
                                        modifier = Modifier.testTag("nav_${dest.route}")
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                ) {
                    if (showChrome && useRail) {
                        NavigationRail(
                            containerColor = palette.surface,
                            contentColor = palette.primaryText
                        ) {
                            RAIL_DESTINATIONS.forEach { dest ->
                                val selected = currentRoute == dest.route
                                val badgeCount = when (dest.route) {
                                    NavRoutes.CHATS -> unreadMessagesTotal.toInt()
                                    NavRoutes.CONNECTIONS -> pendingConnectionRequestsCount
                                    else -> 0
                                }
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (dest.route == NavRoutes.CREATE) pendingRemixOrigin = null
                                        navController.navigate(dest.route) {
                                            popUpTo(NavRoutes.PULSE) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        if (badgeCount > 0) {
                                            BadgedBox(badge = { Badge(containerColor = palette.mutedPurple) { Text(badgeCount.coerceAtMost(99).toString()) } }) {
                                                Icon(
                                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = if (isArabic) dest.labelAr else dest.labelEn
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = if (isArabic) dest.labelAr else dest.labelEn
                                            )
                                        }
                                    },
                                    label = { Text(if (isArabic) dest.labelAr else dest.labelEn) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = palette.primaryText,
                                        selectedTextColor = palette.primaryText,
                                        indicatorColor = palette.mutedPurple.copy(alpha = 0.25f),
                                        unselectedIconColor = palette.secondaryText,
                                        unselectedTextColor = palette.secondaryText
                                    ),
                                    modifier = Modifier.testTag("rail_${dest.route}")
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        if (currentRoute != NavRoutes.SETTINGS) {
                            UpdateReadyBanner(
                                state = updateState,
                                onInstallNow = container.updateManager::installVerifiedUpdateNow,
                                onConfirmInAndroid = { intent -> launchSafeIntent(appContext, intent) },
                                onOpenUnknownSources = { launchSafeIntent(appContext, container.updateManager.getManageUnknownSourcesIntent()) },
                                onDismiss = container.updateManager::dismissUpdatePrompt
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                        NavHost(navController = navController, startDestination = NavRoutes.PULSE) {
                            composable(NavRoutes.PULSE) {
                                val rawPublicCount = (publicMomentsState as? UiState.Success)?.data?.size ?: 0
                                PulseScreen(
                                    isArabic = isArabic,
                                    selectedChannel = selectedChannel,
                                    pulseState = pulseState,
                                    savedMoments = savedMoments,
                                    unreadNotificationCount = visibleNotifications.count { !it.read },
                                    unreadMessagesCount = unreadMessagesTotal.toInt(),
                                    onSelectChannel = vm::selectChannel,
                                    onOpenMoment = { id -> navController.navigate(NavRoutes.momentDetail(id)) },
                                    onResonate = vm::toggleResonate,
                                    onRemix = { origin ->
                                        pendingRemixOrigin = origin
                                        navController.navigate(NavRoutes.CREATE)
                                    },
                                    onSave = vm::toggleSave,
                                    onCreateMoment = {
                                        pendingRemixOrigin = null
                                        navController.navigate(NavRoutes.CREATE)
                                    },
                                    onOpenNotifications = { navController.navigate(NavRoutes.NOTIFICATIONS) },
                                    onOpenChats = {
                                        navController.navigate(NavRoutes.CHATS) { launchSingleTop = true }
                                    },
                                    onOpenUserProfile = openUserProfile,
                                    hasMore = rawPublicCount >= publicPageSize.toInt(),
                                    onLoadMore = vm::loadMorePublicMoments
                                )
                            }

                            composable(NavRoutes.EXPLORE) {
                                val rawPublicCount = (publicMomentsState as? UiState.Success)?.data?.size ?: 0
                                ExploreScreen(
                                    isArabic = isArabic,
                                    query = exploreQuery,
                                    typeFilter = exploreTypeFilter,
                                    momentsState = exploreMomentsState,
                                    savedMoments = savedMoments,
                                    unreadMessagesCount = unreadMessagesTotal.toInt(),
                                    onQueryChange = vm::setExploreQuery,
                                    onTypeFilterChange = vm::setExploreTypeFilter,
                                    onOpenMoment = { id -> navController.navigate(NavRoutes.momentDetail(id)) },
                                    onResonate = vm::toggleResonate,
                                    onRemix = { origin ->
                                        pendingRemixOrigin = origin
                                        navController.navigate(NavRoutes.CREATE)
                                    },
                                    onSave = vm::toggleSave,
                                    onOpenChats = {
                                        navController.navigate(NavRoutes.CHATS) { launchSingleTop = true }
                                    },
                                    onOpenUserProfile = openUserProfile,
                                    hasMore = rawPublicCount >= publicPageSize.toInt(),
                                    onLoadMore = vm::loadMorePublicMoments
                                )
                            }

                            composable(NavRoutes.CREATE) {
                                CreateMomentScreen(
                                    isArabic = isArabic,
                                    originMoment = pendingRemixOrigin,
                                    aiSuggestionState = aiSuggestionState,
                                    onRequestAiSuggestion = { t, d -> vm.requestAiMomentSuggestion(t, d, isArabic) },
                                    onDismissAiSuggestion = vm::clearAiSuggestion,
                                    onSubmit = { title, desc, purpose, type, vis, part, tags, cover, onFinished ->
                                        vm.createMoment(
                                            title = title,
                                            description = desc,
                                            purpose = purpose,
                                            type = type,
                                            visibility = vis,
                                            participation = part,
                                            tags = tags,
                                            coverKey = cover,
                                            originMoment = pendingRemixOrigin,
                                            onCreated = { id ->
                                                pendingRemixOrigin = null
                                                navigateToMomentSafely(navController, id, popUpToPulse = true)
                                            },
                                            onFinished = onFinished
                                        )
                                    }
                                )
                            }

                            composable(NavRoutes.CONNECTIONS) {
                                ConnectionsScreen(
                                    isArabic = isArabic,
                                    currentUserId = currentUserId,
                                    connections = connections,
                                    blocks = blocks,
                                    directoryProfiles = directoryProfiles,
                                    unreadMessagesCount = unreadMessagesTotal.toInt(),
                                    onOpenChats = {
                                        navController.navigate(NavRoutes.CHATS) { launchSingleTop = true }
                                    },
                                    onAcceptRequest = vm::acceptConnection,
                                    onRemoveConnection = vm::removeConnection,
                                    onSendRequest = { vm.sendConnectionRequest(it) },
                                    onBlockUser = vm::blockUser,
                                    onUnblockUser = vm::unblockUser,
                                    onMessageUser = { otherId, otherName ->
                                        vm.startConversation(otherId, otherName) { convId ->
                                            if (windowClass == MomentaWindowClass.EXPANDED) {
                                                splitConversationId = convId
                                                navController.navigate(NavRoutes.CHATS) { launchSingleTop = true }
                                            } else {
                                                navController.navigate(NavRoutes.conversation(convId))
                                            }
                                        }
                                    },
                                    onOpenUserProfile = openUserProfile,
                                    hasMoreDirectory = directoryProfiles.size >= directoryPageSize.toInt(),
                                    onLoadMoreDirectory = vm::loadMoreDirectoryProfiles,
                                    initialTab = requestedConnectionsTab,
                                    onInitialTabConsumed = { requestedConnectionsTab = null }
                                )
                            }

                            composable(NavRoutes.CHATS) {
                                val splitMsgs by remember(splitConversationId) {
                                    if (splitConversationId.isNullOrBlank()) kotlinx.coroutines.flow.flowOf(emptyList())
                                    else vm.observeMessages(splitConversationId!!)
                                }.collectAsStateWithLifecycle(initialValue = emptyList())
                                val splitWallpaperPath by remember(splitConversationId) {
                                    val cid = splitConversationId
                                    if (cid.isNullOrBlank()) kotlinx.coroutines.flow.flowOf(null)
                                    else vm.observeChatWallpaper(cid)
                                }.collectAsStateWithLifecycle(initialValue = null)
                                val splitPageSize = splitConversationId?.let { messagePageSizes[it] ?: 20L } ?: 20L
                                val mergedSplitMsgs = remember(splitMsgs, pendingChatMessages, splitConversationId) {
                                    val syncedIds = splitMsgs.flatMap { listOf(it.id, it.clientMessageId) }.filter { it.isNotBlank() }.toSet()
                                    val pending = pendingChatMessages[splitConversationId].orEmpty()
                                        .filterNot { it.clientMessageId in syncedIds }
                                    splitMsgs + pending
                                }

                                ChatsScreen(
                                    isArabic = isArabic,
                                    currentUserId = currentUserId,
                                    connections = connections,
                                    blocks = blocks,
                                    conversations = conversations,
                                    shareableMoments = shareableMoments,
                                    showBackButton = !useRail,
                                    onBack = { navController.popBackStack() },
                                    onMessageUser = { otherId, otherName ->
                                        vm.startConversation(otherId, otherName) { convId ->
                                            if (windowClass == MomentaWindowClass.EXPANDED) {
                                                splitConversationId = convId
                                            } else {
                                                navController.navigate(NavRoutes.conversation(convId))
                                            }
                                        }
                                    },
                                    onCreateGroupConversation = { title, members ->
                                        vm.createGroupConversation(title, members) { convId ->
                                            if (windowClass == MomentaWindowClass.EXPANDED) {
                                                splitConversationId = convId
                                            } else {
                                                navController.navigate(NavRoutes.conversation(convId))
                                            }
                                        }
                                    },
                                    onOpenConversation = { convId -> navController.navigate(NavRoutes.conversation(convId)) },
                                    onOpenUserProfile = openUserProfile,
                                    onBlockUser = vm::blockUser,
                                    onUnblockUser = vm::unblockUser,
                                    selectedConversationId = splitConversationId,
                                    selectedConversationMessages = mergedSplitMsgs,
                                    onSelectConversationForSplit = { splitConversationId = it },
                                    onSendSplitMessage = { conv, text -> vm.sendMessage(conv, text) },
                                    onSendSplitImageMessage = { conv, uri, caption -> vm.sendImageMessage(conv, uri, caption) },
                                    onSendSplitVoiceMessage = { conv, path, dur, caption -> vm.sendVoiceMessage(conv, path, dur, caption) },
                                    onLoadChatImageBitmap = vm::loadChatMediaBitmap,
                                    onLoadChatAudioFile = vm::loadChatMediaAudioFile,
                                    onRetrySplitMessage = { conv, failed -> vm.retryMessage(conv, failed) },
                                    onShareMomentInSplit = { conv, m, note -> vm.shareMomentInConversation(conv, m, note) },
                                    onMarkSplitRead = vm::markMessagesRead,
                                    onClearSplitUnread = vm::clearConversationUnread,
                                    onLoadPeerVerification = vm::loadPeerVerification,
                                    onMarkPeerVerified = vm::markPeerVerified,
                                    onOpenMoment = { id -> navController.navigate(NavRoutes.momentDetail(id)) },
                                    onReportUser = { uid, reason -> vm.reportContent("USER", uid, reason) },
                                    splitHasMoreMessages = splitMsgs.size >= splitPageSize.toInt(),
                                    onLoadMoreSplitMessages = {
                                        splitConversationId?.let { vm.loadMoreMessages(it) }
                                    },
                                    splitWallpaperPath = splitWallpaperPath,
                                    onSetSplitWallpaper = { path ->
                                        splitConversationId?.let { vm.setChatWallpaper(it, path) }
                                    },
                                    onToggleSplitReaction = { msgId, emoji ->
                                        splitConversationId?.let { vm.toggleMessageReaction(it, msgId, emoji) }
                                    },
                                    onSplitPresenceChanged = vm::setConversationPresence,
                                    onSendSplitReplyMessage = { conv, text, reply ->
                                        vm.sendMessage(conv, text, replyTo = reply)
                                    },
                                    chatAppearance = chatAppearance,
                                    onBubbleShapeChange = vm::setChatBubbleShape,
                                    onBubbleThemeChange = vm::setChatBubbleTheme,
                                    onWallpaperPresetChange = vm::setChatWallpaperPreset,
                                    chatOrganization = chatOrganization,
                                    chatPreviews = chatPreviews,
                                    onEnsurePreviewsLoaded = vm::ensureChatPreviewsLoaded,
                                    onAddChatCategory = vm::addChatCategory,
                                    onRenameChatCategory = vm::renameChatCategory,
                                    onDeleteChatCategory = vm::deleteChatCategory,
                                    onAssignConversationCategory = vm::assignConversationCategory,
                                    onSaveCustomNickname = vm::setCustomNickname
                                )
                            }

                            composable(NavRoutes.PROFILE) {
                                val myCount = (myMomentsState as? UiState.Success)?.data?.size ?: 0
                                ProfileScreen(
                                    isArabic = isArabic,
                                    profile = loadedProfile,
                                    myMomentsState = myMomentsState,
                                    savedMoments = savedMoments,
                                    connectionsCount = connections.count { it.status == "ACCEPTED" },
                                    onOpenMoment = { id -> navController.navigate(NavRoutes.momentDetail(id)) },
                                    onOpenSettings = { navController.navigate(NavRoutes.SETTINGS) },
                                    hasMoreMyMoments = myCount >= myMomentsPageSize.toInt(),
                                    onLoadMoreMyMoments = vm::loadMoreMyMoments
                                )
                            }

                            composable(
                                route = NavRoutes.MOMENT_DETAIL,
                                arguments = listOf(navArgument("momentId") { type = NavType.StringType }),
                                deepLinks = listOf(
                                    navDeepLink { uriPattern = "momenta://moment/{momentId}" },
                                    navDeepLink { uriPattern = "${com.example.BuildConfig.APP_LINKS_BASE_URL}/moment/{momentId}" }
                                )
                            ) { entry ->
                                val momentId = entry.arguments?.getString("momentId").orEmpty()
                                val detailVm: MomentDetailViewModel = viewModel(
                                    key = "${currentUserId}_$momentId",
                                    factory = MomentDetailViewModel.factory(momentId, currentUserId, container)
                                )
                                val detailMomentState by detailVm.momentState.collectAsStateWithLifecycle()
                                val contributions by detailVm.contributions.collectAsStateWithLifecycle()
                                val events by detailVm.events.collectAsStateWithLifecycle()
                                val rippleBranches by detailVm.rippleBranches.collectAsStateWithLifecycle()
                                val uploadProgress by detailVm.uploadProgress.collectAsStateWithLifecycle()
                                val isResonated by detailVm.isResonated.collectAsStateWithLifecycle()
                                val archiveRequests by detailVm.archiveRequests.collectAsStateWithLifecycle()
                                val archiveSummaryState by detailVm.archiveSummaryState.collectAsStateWithLifecycle()
                                val detailFeedback by detailVm.feedback.collectAsStateWithLifecycle()
                                val contribPageSize by detailVm.contributionsPageSize.collectAsStateWithLifecycle()
                                val eventsPageSize by detailVm.eventsPageSize.collectAsStateWithLifecycle()

                                LaunchedEffect(detailFeedback) {
                                    val msg = detailFeedback
                                    if (msg != null) {
                                        snackbarHostState.showSnackbar(msg)
                                        detailVm.clearFeedback()
                                    }
                                }

                                val loadedMoment = (detailMomentState as? UiState.Success)?.data
                                val blockedIds = remember(blocks) { blocks.map { it.blockedId }.toSet() }
                                val isAuthorBlocked = loadedMoment != null && loadedMoment.ownerId in blockedIds
                                val authorConnectionState = remember(currentUserId, loadedMoment?.ownerId, connections) {
                                    resolveConnectionRelationship(
                                        currentUserId = currentUserId,
                                        targetUserId = loadedMoment?.ownerId.orEmpty(),
                                        connections = connections
                                    )
                                }

                                MomentDetailScreen(
                                    isArabic = isArabic,
                                    currentUserId = currentUserId,
                                    momentState = detailMomentState,
                                    contributions = contributions,
                                    events = events,
                                    rippleBranches = rippleBranches,
                                    conversations = conversations,
                                    uploadProgress = uploadProgress,
                                    isResonated = isResonated,
                                    archiveRequests = archiveRequests,
                                    archiveSummaryState = archiveSummaryState,
                                    onBack = { navController.popBackStack() },
                                    onResonate = detailVm::toggleResonance,
                                    onJoin = detailVm::joinMoment,
                                    onRemix = { origin ->
                                        pendingRemixOrigin = origin
                                        navController.navigate(NavRoutes.CREATE)
                                    },
                                    onOpenOrigin = { origId -> navController.navigate(NavRoutes.momentDetail(origId)) },
                                    onOpenRippleExplorer = { rootId, focusId, mode ->
                                        navController.navigate(NavRoutes.rippleExplorer(rootId, focusId, mode))
                                    },
                                    onShareToConversation = { conv, m -> vm.shareMomentInConversation(conv, m) },
                                    onAddContribution = { type, body, link, img, prompt, answer, onFinished ->
                                        detailVm.submitContribution(
                                            authorName = loadedProfile?.displayName ?: userDisplayName ?: "Member",
                                            authorPseudonym = loadedProfile?.pseudonym.orEmpty(),
                                            contentType = type,
                                            body = body,
                                            linkUrl = link,
                                            imageUri = img,
                                            structuredPrompt = prompt,
                                            structuredAnswer = answer,
                                            onAdded = {},
                                            onFinished = onFinished
                                        )
                                    },
                                    onEditMoment = detailVm::updateMoment,
                                    onEditContribution = detailVm::editContribution,
                                    onDeleteContribution = detailVm::deleteContribution,
                                    onInitiateClosing = detailVm::initiateClosing,
                                    onRespondConsent = detailVm::respondToConsent,
                                    onFinalizeArchive = detailVm::finalizeArchive,
                                    onGenerateArchiveSummary = { detailVm.generateArchiveSummary(isArabic) },
                                    onReport = { id, reason -> vm.reportContent("MOMENT", id, reason) },
                                    isAuthorBlocked = isAuthorBlocked,
                                    authorConnectionState = authorConnectionState,
                                    onSendConnectionRequest = { targetId, targetName ->
                                        vm.sendConnectionRequest(targetId, targetName)
                                    },
                                    onAcceptConnection = vm::acceptConnection,
                                    onRemoveConnection = vm::removeConnection,
                                    onOpenUserProfile = openUserProfile,
                                    onToggleBlockAuthor = { targetId ->
                                        if (targetId in blockedIds) vm.unblockUser(targetId)
                                        else vm.blockUser(targetId)
                                    },
                                    onDeleteMoment = { onFinished ->
                                        detailVm.deleteMoment(
                                            onDeleted = { navController.popBackStack() },
                                            onFinished = onFinished
                                        )
                                    },
                                    hasMoreContributions = contributions.size >= contribPageSize.toInt(),
                                    onLoadMoreContributions = detailVm::loadMoreContributions,
                                    hasMoreEvents = events.size >= eventsPageSize.toInt(),
                                    onLoadMoreEvents = detailVm::loadMoreEvents
                                )
                            }

                            composable(
                                route = NavRoutes.RIPPLE_EXPLORER,
                                arguments = listOf(
                                    navArgument("rootMomentId") { type = NavType.StringType },
                                    navArgument("focusId") { type = NavType.StringType; defaultValue = "" },
                                    navArgument("mode") { type = NavType.StringType; defaultValue = RippleViewMode.THREAD.name }
                                )
                            ) { entry ->
                                val rootId = entry.arguments?.getString("rootMomentId").orEmpty()
                                val focusId = entry.arguments?.getString("focusId").orEmpty()
                                val modeName = entry.arguments?.getString("mode").orEmpty()
                                val initialMode = runCatching { RippleViewMode.valueOf(modeName) }.getOrDefault(RippleViewMode.THREAD)

                                val lineageVm: MomentDetailViewModel = viewModel(
                                    key = "${currentUserId}_lineage_$rootId",
                                    factory = MomentDetailViewModel.factory(rootId, currentUserId, container)
                                )
                                val rootState by lineageVm.momentState.collectAsStateWithLifecycle()
                                val lineageMoments by lineageVm.lineageMoments.collectAsStateWithLifecycle()
                                val pageSize by lineageVm.lineagePageSize.collectAsStateWithLifecycle()
                                val rootMoment = (rootState as? UiState.Success)?.data
                                val blockedIds = remember(blocks) { blocks.map { it.blockedId }.toSet() }

                                RippleExplorationScreen(
                                    isArabic = isArabic,
                                    currentUserId = currentUserId,
                                    rootMoment = rootMoment,
                                    lineageMoments = lineageMoments,
                                    blockedIds = blockedIds,
                                    initialFocusId = focusId.ifBlank { rootId },
                                    initialMode = initialMode,
                                    hasMore = lineageMoments.size >= pageSize.toInt(),
                                    onLoadMore = lineageVm::loadMoreLineage,
                                    onBack = { navController.popBackStack() },
                                    onOpenMoment = { id -> navController.navigate(NavRoutes.momentDetail(id)) },
                                    onOpenUserProfile = openUserProfile
                                )
                            }

                            composable(
                                route = NavRoutes.USER_PROFILE,
                                arguments = listOf(navArgument("userId") { type = NavType.StringType })
                            ) { entry ->
                                val targetUserId = entry.arguments?.getString("userId").orEmpty()
                                var userMomentsLimit by remember(targetUserId) { mutableStateOf(12L) }
                                val targetProfileState by remember(targetUserId) {
                                    kotlinx.coroutines.flow.flow {
                                        emit(UiState.Loading)
                                        vm.observeUserProfile(targetUserId).collect { emit(UiState.Success(it)) }
                                    }
                                }.collectAsStateWithLifecycle(initialValue = UiState.Loading)
                                val targetMoments by remember(targetUserId, userMomentsLimit) {
                                    vm.observeUserMoments(targetUserId, userMomentsLimit)
                                }.collectAsStateWithLifecycle(initialValue = emptyList())
                                val blockedIds = remember(blocks) { blocks.map { it.blockedId }.toSet() }
                                val relState = remember(currentUserId, targetUserId, connections) {
                                    resolveConnectionRelationship(currentUserId, targetUserId, connections)
                                }

                                val loadedTargetProfile = (targetProfileState as? UiState.Success)?.data
                                UserProfileScreen(
                                    isArabic = isArabic,
                                    targetUserId = targetUserId,
                                    profile = loadedTargetProfile,
                                    isLoading = targetProfileState is UiState.Loading,
                                    connectionState = relState,
                                    isBlocked = targetUserId in blockedIds,
                                    moments = targetMoments,
                                    savedMoments = savedMoments,
                                    hasMoreMoments = targetMoments.size >= userMomentsLimit.toInt(),
                                    onLoadMoreMoments = { userMomentsLimit += 12L },
                                    onBack = { navController.popBackStack() },
                                    onSendConnectionRequest = { uid, name -> vm.sendConnectionRequest(uid, name) },
                                    onAcceptConnection = vm::acceptConnection,
                                    onRemoveConnection = vm::removeConnection,
                                    onMessageUser = { uid, name ->
                                        vm.startConversation(uid, name) { convId ->
                                            navController.navigate(NavRoutes.conversation(convId))
                                        }
                                    },
                                    onBlockUser = vm::blockUser,
                                    onUnblockUser = vm::unblockUser,
                                    onReportUser = { uid, reason -> vm.reportContent("USER", uid, reason) },
                                    onOpenMoment = { id -> navController.navigate(NavRoutes.momentDetail(id)) },
                                    onResonateMoment = vm::toggleResonate,
                                    onRemixMoment = { origin ->
                                        pendingRemixOrigin = origin
                                        navController.navigate(NavRoutes.CREATE)
                                    },
                                    onSaveMoment = vm::toggleSave
                                )
                            }

                            composable(
                                route = NavRoutes.CONVERSATION,
                                arguments = listOf(navArgument("conversationId") { type = NavType.StringType }),
                                deepLinks = listOf(
                                    navDeepLink { uriPattern = "momenta://conversation/{conversationId}" },
                                    navDeepLink { uriPattern = "${com.example.BuildConfig.APP_LINKS_BASE_URL}/conversation/{conversationId}" }
                                )
                            ) { entry ->
                                val convId = entry.arguments?.getString("conversationId").orEmpty()
                                val conversation = conversations.firstOrNull { it.id == convId }
                                val messages by remember(convId) { vm.observeMessages(convId) }
                                    .collectAsStateWithLifecycle(initialValue = emptyList())
                                val convWallpaperPath by remember(convId) { vm.observeChatWallpaper(convId) }
                                    .collectAsStateWithLifecycle(initialValue = null)
                                val convPageSize = messagePageSizes[convId] ?: 20L
                                val mergedMessages = remember(messages, pendingChatMessages, convId) {
                                    val syncedIds = messages.flatMap { listOf(it.id, it.clientMessageId) }.filter { it.isNotBlank() }.toSet()
                                    val pending = pendingChatMessages[convId].orEmpty()
                                        .filterNot { it.clientMessageId in syncedIds }
                                    messages + pending
                                }
                                val blockedIds = remember(blocks) { blocks.map { it.blockedId }.toSet() }
                                val peerId = remember(conversation, currentUserId) {
                                    conversation?.takeIf { !it.isGroupConversation }?.memberUids?.firstOrNull { it != currentUserId }
                                }
                                ConversationScreen(
                                    isArabic = isArabic,
                                    currentUserId = currentUserId,
                                    conversation = conversation,
                                    messages = mergedMessages,
                                    shareableMoments = shareableMoments,
                                    onBack = { navController.popBackStack() },
                                    onSendMessage = { text ->
                                        if (conversation != null) vm.sendMessage(conversation, text)
                                    },
                                    onRetryMessage = { failed ->
                                        if (conversation != null) vm.retryMessage(conversation, failed)
                                    },
                                    onShareMoment = { m, note ->
                                        if (conversation != null) vm.shareMomentInConversation(conversation, m, note)
                                    },
                                    onOpenMoment = { id -> navController.navigate(NavRoutes.momentDetail(id)) },
                                    onOpenUserProfile = openUserProfile,
                                    onMarkRead = { msgs -> vm.markMessagesRead(convId, msgs) },
                                    onLoadPeerVerification = vm::loadPeerVerification,
                                    onMarkPeerVerified = vm::markPeerVerified,
                                    onReportUser = { uid, reason -> vm.reportContent("USER", uid, reason) },
                                    onBlockUser = vm::blockUser,
                                    onUnblockUser = vm::unblockUser,
                                    isPeerBlocked = peerId != null && peerId in blockedIds,
                                    onSendImageMessage = { uri, caption ->
                                        if (conversation != null) vm.sendImageMessage(conversation, uri, caption)
                                    },
                                    onSendVoiceMessage = { path, dur, caption ->
                                        if (conversation != null) vm.sendVoiceMessage(conversation, path, dur, caption)
                                    },
                                    onLoadChatImageBitmap = vm::loadChatMediaBitmap,
                                    onLoadChatAudioFile = vm::loadChatMediaAudioFile,
                                    hasMoreMessages = messages.size >= convPageSize.toInt(),
                                    onLoadMoreMessages = { vm.loadMoreMessages(convId) },
                                    wallpaperPath = convWallpaperPath,
                                    onSetWallpaper = { path -> vm.setChatWallpaper(convId, path) },
                                    onToggleReaction = { msgId, emoji -> vm.toggleMessageReaction(convId, msgId, emoji) },
                                    onPresenceChanged = vm::setConversationPresence,
                                    onSendReplyMessage = { text, reply ->
                                        if (conversation != null) vm.sendMessage(conversation, text, replyTo = reply)
                                    },
                                    appearance = chatAppearance,
                                    onBubbleShapeChange = vm::setChatBubbleShape,
                                    onBubbleThemeChange = vm::setChatBubbleTheme,
                                    onWallpaperPresetChange = vm::setChatWallpaperPreset,
                                    displayTitleOverride = conversation?.let { chatOrganization.customNicknameFor(it, currentUserId) },
                                    onClearUnread = { if (conversation != null) vm.clearConversationUnread(conversation) }
                                )
                            }

                            composable(NavRoutes.NOTIFICATIONS) {
                                NotificationsScreen(
                                    isArabic = isArabic,
                                    notifications = visibleNotifications,
                                    groupingEnabled = notificationPrefs.groupingEnabled,
                                    onBack = { navController.popBackStack() },
                                    onOpenPreferences = { navController.navigate(NavRoutes.NOTIFICATION_PREFS) },
                                    onMarkAllRead = vm::markAllNotificationsRead,
                                    onOpenNotification = { n ->
                                        vm.markNotificationRead(n.id)
                                        when {
                                            n.kind == "CONNECTION_REQUEST" -> {
                                                requestedConnectionsTab = 1
                                                navController.navigate(NavRoutes.CONNECTIONS) {
                                                    popUpTo(NavRoutes.PULSE) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            }
                                            n.kind == "MESSAGE" && n.targetId.isNotBlank() -> navController.navigate(NavRoutes.conversation(n.targetId))
                                            n.targetId.isNotBlank() -> navController.navigate(NavRoutes.momentDetail(n.targetId))
                                        }
                                    },
                                    onOpenUserProfile = openUserProfile,
                                    hasMore = rawNotifications.size >= notificationsPageSize.toInt(),
                                    onLoadMore = vm::loadMoreNotifications
                                )
                            }

                            composable(NavRoutes.NOTIFICATION_PREFS) {
                                NotificationPreferencesScreen(
                                    isArabic = isArabic,
                                    initialPrefs = notificationPrefs,
                                    interestSignals = interestSignals,
                                    onBack = { navController.popBackStack() },
                                    onSave = { updated ->
                                        vm.saveNotificationPrefs(updated, isArabic)
                                        navController.popBackStack()
                                    }
                                )
                            }

                            composable(NavRoutes.SETTINGS) {
                                SettingsScreen(
                                    isArabic = isArabic,
                                    currentLanguage = language,
                                    languageMode = languageMode,
                                    themeMode = themeMode,
                                    profile = loadedProfile,
                                    privateInfo = privateInfo,
                                    onBack = { navController.popBackStack() },
                                    onLanguageModeChange = { mode ->
                                        onLanguageModeChange(mode)
                                        vm.setLanguageMode(mode)
                                    },
                                    onThemeModeChange = { mode ->
                                        onThemeModeChange(mode)
                                        vm.setThemeMode(mode)
                                    },
                                    selectedAppIcon = selectedAppIcon,
                                    onAppIconChange = { option -> vm.setAppIcon(appContext, option) },
                                    onSaveProfile = vm::updateProfile,
                                    onSavePrivacy = vm::updatePrivacy,
                                    onOpenNotificationPrefs = { navController.navigate(NavRoutes.NOTIFICATION_PREFS) },
                                    updateState = updateState,
                                    onCheckUpdates = container.updateManager::checkForUpdatesManually,
                                    onToggleUpdateMobileData = container.updateManager::setAllowMobileData,
                                    onStartOrRetryUpdateDownload = { container.updateManager.startOrRetryDownload(autoStartInstall = false) },
                                    onCancelUpdateDownload = container.updateManager::cancelDownload,
                                    onInstallUpdateNow = container.updateManager::installVerifiedUpdateNow,
                                    onConfirmUpdateInAndroid = { intent -> launchSafeIntent(appContext, intent) },
                                    onOpenUnknownSources = { launchSafeIntent(appContext, container.updateManager.getManageUnknownSourcesIntent()) },
                                    onSignOut = onSignOut
                                )
                            }
                        }
                        }
                    }
                }
            }
        }
    }

    InAppNotificationBanner(
        payload = activeBannerPayload,
        isArabic = isArabic,
        onOpen = { notif ->
            vm.markNotificationRead(notif.id)
            when {
                notif.kind == "MESSAGE" && notif.targetId.isNotBlank() ->
                    navigateToConversationSafely(navController, notif.targetId)
                notif.kind == "CONNECTION_REQUEST" -> {
                    requestedConnectionsTab = 1
                    navController.navigate(NavRoutes.CONNECTIONS) {
                        popUpTo(NavRoutes.PULSE) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }
        },
        onDismiss = { activeBannerPayload = null },
        modifier = Modifier.align(Alignment.TopCenter)
    )
    }
}

private fun navigateToMomentSafely(
    navController: androidx.navigation.NavController,
    momentId: String,
    popUpToPulse: Boolean = false
) {
    val cleanId = momentId.trim()
    if (cleanId.isBlank() || cleanId.contains("/")) return
    try {
        navController.navigate(NavRoutes.momentDetail(cleanId)) {
            if (popUpToPulse) {
                popUpTo(NavRoutes.PULSE)
            }
            launchSingleTop = true
        }
    } catch (_: IllegalArgumentException) {
    } catch (_: IllegalStateException) {
    }
}

private fun navigateToConversationSafely(
    navController: androidx.navigation.NavController,
    conversationId: String
) {
    val cleanId = conversationId.trim()
    if (cleanId.isBlank() || cleanId.contains("/")) return
    try {
        navController.navigate(NavRoutes.conversation(cleanId)) {
            launchSingleTop = true
        }
    } catch (_: IllegalArgumentException) {
    } catch (_: IllegalStateException) {
    }
}

private fun navigateToUserProfileSafely(
    navController: androidx.navigation.NavController,
    currentUserId: String,
    userId: String
) {
    val cleanId = userId.trim()
    if (cleanId.isBlank() || cleanId.contains("/")) return
    try {
        if (cleanId == currentUserId) {
            navController.navigate(NavRoutes.PROFILE) {
                popUpTo(NavRoutes.PULSE) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(NavRoutes.userProfile(cleanId)) {
                launchSingleTop = true
            }
        }
    } catch (_: IllegalArgumentException) {
    } catch (_: IllegalStateException) {
    }
}
