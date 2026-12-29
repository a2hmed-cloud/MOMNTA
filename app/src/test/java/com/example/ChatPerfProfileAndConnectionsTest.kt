package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.AppLanguage
import com.example.core.common.ProvideMomentaLocale
import com.example.core.designsystem.MomentCard
import com.example.core.designsystem.MomentaTheme
import com.example.core.firebase.ActiveChatTracker
import com.example.core.media.ChatAudioPlayer
import com.example.core.media.ChatAudioRecorder
import com.example.core.media.VoiceRecorderState
import com.google.firebase.Timestamp
import java.util.Date
import com.example.domain.model.AppNotification
import com.example.domain.model.ChatMessage
import com.example.domain.model.ConnectionEdge
import com.example.domain.model.ConnectionRelationship
import com.example.domain.model.Conversation
import com.example.domain.model.Moment
import com.example.domain.model.ResolvedConnectionState
import com.example.domain.model.UserProfile
import com.example.domain.model.resolveConnectionRelationship
import com.example.ui.screens.ConnectionsScreen
import com.example.ui.screens.ConversationScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.UserProfileScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChatPerfProfileAndConnectionsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `resolveConnectionRelationship handles all states accurately`() {
        val self = resolveConnectionRelationship("u1", "u1", emptyList())
        assertEquals(ConnectionRelationship.SELF, self.relationship)

        val none = resolveConnectionRelationship("u1", "u2", emptyList())
        assertEquals(ConnectionRelationship.NONE, none.relationship)
        assertNull(none.edge)

        val sentEdge = ConnectionEdge(
            id = "u1_u2",
            requesterId = "u1",
            targetId = "u2",
            memberUids = listOf("u1", "u2"),
            status = "PENDING"
        )
        val sent = resolveConnectionRelationship("u1", "u2", listOf(sentEdge))
        assertEquals(ConnectionRelationship.REQUEST_SENT, sent.relationship)
        assertEquals("u1_u2", sent.edge?.id)

        val receivedEdge = ConnectionEdge(
            id = "u1_u3",
            requesterId = "u3",
            targetId = "u1",
            memberUids = listOf("u1", "u3"),
            status = "PENDING"
        )
        val received = resolveConnectionRelationship("u1", "u3", listOf(receivedEdge))
        assertEquals(ConnectionRelationship.REQUEST_RECEIVED, received.relationship)

        val connectedEdge = ConnectionEdge(
            id = "u1_u4",
            requesterId = "u4",
            targetId = "u1",
            memberUids = listOf("u1", "u4"),
            status = "ACCEPTED"
        )
        val connected = resolveConnectionRelationship("u1", "u4", listOf(connectedEdge))
        assertEquals(ConnectionRelationship.CONNECTED, connected.relationship)
        assertEquals("u1_u4", connected.edge?.id)
    }

    @Test
    fun `chatAudioRecorder and player handle idle cancel and stop safely`() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val recorder = ChatAudioRecorder(ctx)
        assertEquals(VoiceRecorderState.Idle, recorder.state.value)
        recorder.cancelFireAndForget()
        assertEquals(VoiceRecorderState.Idle, recorder.state.value)

        val player = ChatAudioPlayer()
        assertNull(player.state.value.activeKey)
        player.stopFireAndForget()
        assertNull(player.state.value.activeKey)
    }

    @Test
    fun `conversationScreen composer clears on send transitions mic to send and opens header and sender profiles`() {
        val groupConv = Conversation(
            id = "grp_1",
            memberUids = listOf("u1", "u2", "u3"),
            memberNames = listOf("Nadia", "Karim", "Laila"),
            title = "Studio Circle",
            conversationKind = "GROUP"
        )
        val dmConv = Conversation(
            id = "dm_1",
            memberUids = listOf("u1", "u2"),
            memberNames = listOf("Nadia", "Karim"),
            title = "Karim",
            conversationKind = "DIRECT"
        )
        val sent = mutableListOf<String>()
        val openedProfiles = mutableListOf<String>()

        composeTestRule.setContent {
            ProvideMomentaLocale(language = AppLanguage.EN) {
                MomentaTheme(isArabic = false, darkTheme = true) {
                    ConversationScreen(
                        isArabic = false,
                        currentUserId = "u1",
                        conversation = groupConv,
                        messages = listOf(
                            ChatMessage(
                                id = "m1",
                                conversationId = "grp_1",
                                senderId = "u2",
                                senderName = "Karim",
                                body = "Hey everyone",
                                memberUids = listOf("u1", "u2", "u3")
                            )
                        ),
                        onBack = {},
                        onSendMessage = { sent.add(it) },
                        onOpenUserProfile = { openedProfiles.add(it) }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        // Empty input shows mic button
        composeTestRule.onNodeWithTag("record_voice_btn").assertIsDisplayed()
        // Tap sender name in group chat -> opens u2
        composeTestRule.onNodeWithTag("chat_sender_name_m1").performClick()
        assertEquals(listOf("u2"), openedProfiles)

        // Multiline text switches mic -> send, clears draft on send
        val longText = "Line 1\nLine 2\nLine 3 from isolated composer"
        composeTestRule.onNodeWithTag("message_input").performTextInput(longText)
        composeTestRule.onNodeWithTag("send_message_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf(longText), sent)
        composeTestRule.onNodeWithTag("record_voice_btn").assertIsDisplayed()

        // Also check DM header profile tap in separate compose rule call? No, verify here via DM
        assertTrue(dmConv.memberUids.contains("u2"))
    }

    @Test
    fun `conversationScreen DM header tap opens peer profile`() {
        val dmConv = Conversation(
            id = "dm_1",
            memberUids = listOf("u1", "u2"),
            memberNames = listOf("Nadia", "Karim"),
            title = "Karim",
            conversationKind = "DIRECT"
        )
        var openedUid = ""
        composeTestRule.setContent {
            ProvideMomentaLocale(language = AppLanguage.EN) {
                MomentaTheme(isArabic = false, darkTheme = true) {
                    ConversationScreen(
                        isArabic = false,
                        currentUserId = "u1",
                        conversation = dmConv,
                        messages = emptyList(),
                        onBack = {},
                        onSendMessage = {},
                        onOpenUserProfile = { openedUid = it }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("conversation_header_profile_btn").assertIsDisplayed().performClick()
        assertEquals("u2", openedUid)
    }

    @Test
    fun `userProfileScreen supports all connection states blocked and unavailable states`() {
        val profile = UserProfile(
            userId = "u2",
            displayName = "Karim",
            pseudonym = "karim_art",
            bio = "Sound & architecture",
            momentsCount = 5,
            contributionsCount = 12,
            remixesCount = 3
        )
        var actionLog = ""
        val stateHolder = androidx.compose.runtime.mutableStateOf(
            ResolvedConnectionState(ConnectionRelationship.NONE)
        )
        val blockedHolder = androidx.compose.runtime.mutableStateOf(false)
        val profileHolder = androidx.compose.runtime.mutableStateOf<UserProfile?>(profile)

        composeTestRule.setContent {
            ProvideMomentaLocale(language = AppLanguage.EN) {
                MomentaTheme(isArabic = false, darkTheme = true) {
                    UserProfileScreen(
                        isArabic = false,
                        targetUserId = "u2",
                        profile = profileHolder.value,
                        isLoading = false,
                        connectionState = stateHolder.value,
                        isBlocked = blockedHolder.value,
                        onBack = {},
                        onSendConnectionRequest = { uid, _ -> actionLog = "connect:$uid" },
                        onAcceptConnection = { id -> actionLog = "accept:$id" },
                        onRemoveConnection = { id -> actionLog = "remove:$id" },
                        onMessageUser = { uid, _ -> actionLog = "message:$uid" },
                        onBlockUser = { uid -> actionLog = "block:$uid" },
                        onUnblockUser = { uid -> actionLog = "unblock:$uid" },
                        onReportUser = { _, _ -> },
                        onOpenMoment = {}
                    )
                }
            }
        }

        // NONE -> Connect
        composeTestRule.onNodeWithTag("user_profile_connect_btn").assertIsDisplayed().performClick()
        assertEquals("connect:u2", actionLog)

        // REQUEST_SENT -> Cancel
        val edge = ConnectionEdge(id = "u1_u2", requesterId = "u1", targetId = "u2", memberUids = listOf("u1", "u2"), status = "PENDING")
        composeTestRule.runOnIdle {
            stateHolder.value = ResolvedConnectionState(ConnectionRelationship.REQUEST_SENT, edge)
        }
        composeTestRule.onNodeWithTag("user_profile_request_sent_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("user_profile_cancel_request_btn").performClick()
        assertEquals("remove:u1_u2", actionLog)

        // REQUEST_RECEIVED -> Accept
        composeTestRule.runOnIdle {
            stateHolder.value = ResolvedConnectionState(ConnectionRelationship.REQUEST_RECEIVED, edge.copy(requesterId = "u2", targetId = "u1"))
        }
        composeTestRule.onNodeWithTag("user_profile_accept_btn").assertIsDisplayed().performClick()
        assertEquals("accept:u1_u2", actionLog)

        // CONNECTED -> Message
        composeTestRule.runOnIdle {
            stateHolder.value = ResolvedConnectionState(ConnectionRelationship.CONNECTED, edge.copy(status = "ACCEPTED"))
        }
        composeTestRule.onNodeWithTag("user_profile_connected_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("user_profile_message_btn").performClick()
        assertEquals("message:u2", actionLog)

        // Blocked banner -> Unblock
        composeTestRule.runOnIdle { blockedHolder.value = true }
        composeTestRule.onNodeWithTag("user_profile_blocked_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("user_profile_unblock_btn").performClick()
        assertEquals("unblock:u2", actionLog)

        // Unavailable profile
        composeTestRule.runOnIdle {
            blockedHolder.value = false
            profileHolder.value = null
        }
        composeTestRule.onNodeWithTag("user_profile_unavailable").assertIsDisplayed()
    }

    @Test
    fun `connectionsScreen has zero follow buttons shows outgoing requests and opens user profiles`() {
        val acceptedEdge = ConnectionEdge(
            id = "u1_u2",
            requesterId = "u1",
            requesterName = "Nadia",
            targetId = "u2",
            targetName = "Karim",
            memberUids = listOf("u1", "u2"),
            status = "ACCEPTED"
        )
        val outgoingEdge = ConnectionEdge(
            id = "u1_u3",
            requesterId = "u1",
            requesterName = "Nadia",
            targetId = "u3",
            targetName = "Laila",
            memberUids = listOf("u1", "u3"),
            status = "PENDING"
        )
        val discoverUser = UserProfile(userId = "u4", displayName = "Omar", pseudonym = "omar_k")
        val openedProfiles = mutableListOf<String>()

        composeTestRule.setContent {
            ProvideMomentaLocale(language = AppLanguage.EN) {
                MomentaTheme(isArabic = false, darkTheme = true) {
                    ConnectionsScreen(
                        isArabic = false,
                        currentUserId = "u1",
                        connections = listOf(acceptedEdge, outgoingEdge),
                        blocks = emptyList(),
                        directoryProfiles = listOf(discoverUser),
                        unreadMessagesCount = 2,
                        onOpenChats = {},
                        onAcceptRequest = {},
                        onRemoveConnection = {},
                        onSendRequest = {},
                        onBlockUser = {},
                        onUnblockUser = {},
                        onMessageUser = { _, _ -> },
                        onOpenUserProfile = { openedProfiles.add(it) }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        // Zero Follow buttons anywhere and Messages tab is separated into its own screen
        composeTestRule.onNodeWithTag("follow_btn_u4").assertDoesNotExist()
        composeTestRule.onNodeWithText("Follow").assertDoesNotExist()
        composeTestRule.onNodeWithTag("connections_tab_messages").assertDoesNotExist()
        composeTestRule.onNodeWithTag("connections_chats_btn").assertIsDisplayed()

        // Tap connected card and discover card
        composeTestRule.onNodeWithTag("connected_user_card_u2").performClick()
        composeTestRule.onNodeWithTag("discover_user_card_u4").performClick()
        assertEquals(listOf("u2", "u4"), openedProfiles)

        // Switch to Requests tab and verify outgoing request card opens target profile
        composeTestRule.onNodeWithTag("connections_tab_requests").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("request_outgoing_card_u3").assertIsDisplayed().performClick()
        assertEquals(listOf("u2", "u4", "u3"), openedProfiles)
    }

    @Test
    fun `momentCard and notificationsScreen open author and actor profiles`() {
        val sampleMoment = Moment(
            id = "m_card_1",
            ownerId = "u9",
            ownerDisplayName = "Salma",
            title = "Quiet Courtyard",
            description = "Notes on dusk"
        )
        val sampleNotif = AppNotification(
            id = "n1",
            userId = "u1",
            actorId = "u8",
            actorName = "Tarek",
            kind = "RESONATED",
            title = "Tarek resonated",
            body = "With your moment"
        )
        val openedProfiles = mutableListOf<String>()
        val showNotif = androidx.compose.runtime.mutableStateOf(false)

        composeTestRule.setContent {
            ProvideMomentaLocale(language = AppLanguage.EN) {
                MomentaTheme(isArabic = false, darkTheme = true) {
                    if (!showNotif.value) {
                        MomentCard(
                            moment = sampleMoment,
                            isArabic = false,
                            onOpen = {},
                            onResonate = {},
                            onRemix = {},
                            onSave = {},
                            onOpenAuthorProfile = { openedProfiles.add(it) }
                        )
                    } else {
                        NotificationsScreen(
                            isArabic = false,
                            notifications = listOf(sampleNotif),
                            onBack = {},
                            onOpenNotification = {},
                            onOpenUserProfile = { openedProfiles.add(it) }
                        )
                    }
                }
            }
        }
        composeTestRule.onNodeWithTag("moment_author_m_card_1").performClick()
        composeTestRule.runOnIdle { showNotif.value = true }
        composeTestRule.onNodeWithTag("notif_actor_n1").performClick()
        assertEquals(listOf("u9", "u8"), openedProfiles)
    }

    @Test
    fun `activeChatTracker suppresses only active conversation while app is in foreground`() {
        ActiveChatTracker.setAppForeground(false)
        ActiveChatTracker.clearActiveConversation(null)

        ActiveChatTracker.setActiveConversation("dm_1")
        // Backgrounded -> never suppress
        assertFalse(ActiveChatTracker.shouldSuppressMessageNotification("dm_1"))

        ActiveChatTracker.setAppForeground(true)
        assertTrue(ActiveChatTracker.shouldSuppressMessageNotification("dm_1"))
        assertTrue(ActiveChatTracker.shouldSuppressMessageNotification("  dm_1  "))
        assertFalse(ActiveChatTracker.shouldSuppressMessageNotification("dm_2"))
        assertFalse(ActiveChatTracker.shouldSuppressMessageNotification(""))
        assertFalse(ActiveChatTracker.shouldSuppressMessageNotification(null))

        // Clearing a different conversation must not clear the current active chat
        ActiveChatTracker.clearActiveConversation("dm_2")
        assertTrue(ActiveChatTracker.shouldSuppressMessageNotification("dm_1"))

        // Clearing the matching conversation disables suppression
        ActiveChatTracker.clearActiveConversation("dm_1")
        assertFalse(ActiveChatTracker.shouldSuppressMessageNotification("dm_1"))

        ActiveChatTracker.setAppForeground(false)
    }

    @Test
    fun `conversation isMemberActivelyViewing enforces presence window and clock skew bounds`() {
        val nowMs = 1_700_000_000_000L
        val conversation = Conversation(
            id = "dm_1",
            memberUids = listOf("u1", "u2"),
            activeMembers = mapOf(
                "fresh" to Timestamp(Date(nowMs - 30_000L)),
                "expired" to Timestamp(Date(nowMs - 125_000L)),
                "small_skew" to Timestamp(Date(nowMs + 10_000L)),
                "huge_skew" to Timestamp(Date(nowMs + 45_000L))
            )
        )

        assertTrue(conversation.isMemberActivelyViewing("fresh", nowMs))
        assertFalse(conversation.isMemberActivelyViewing("expired", nowMs))
        assertFalse(conversation.isMemberActivelyViewing("missing", nowMs))
        assertTrue(conversation.isMemberActivelyViewing("small_skew", nowMs))
        assertFalse(conversation.isMemberActivelyViewing("huge_skew", nowMs))
    }

    @Test
    fun `conversationScreen emits presence enter on resume and leave on dispose`() {
        ActiveChatTracker.setAppForeground(true)
        ActiveChatTracker.clearActiveConversation(null)
        val dmConv = Conversation(
            id = "dm_presence",
            memberUids = listOf("u1", "u2"),
            memberNames = listOf("Nadia", "Karim"),
            title = "Karim",
            conversationKind = "DIRECT"
        )
        val events = mutableListOf<Pair<String, Boolean>>()
        val showChat = androidx.compose.runtime.mutableStateOf(true)

        composeTestRule.setContent {
            ProvideMomentaLocale(language = AppLanguage.EN) {
                MomentaTheme(isArabic = false, darkTheme = true) {
                    if (showChat.value) {
                        ConversationScreen(
                            isArabic = false,
                            currentUserId = "u1",
                            conversation = dmConv,
                            messages = emptyList(),
                            onBack = {},
                            onSendMessage = {},
                            onPresenceChanged = { convId, active ->
                                events.add(convId to active)
                            }
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        assertEquals(listOf("dm_presence" to true), events)
        assertTrue(ActiveChatTracker.shouldSuppressMessageNotification("dm_presence"))

        composeTestRule.runOnIdle { showChat.value = false }
        composeTestRule.waitForIdle()
        assertEquals(listOf("dm_presence" to true, "dm_presence" to false), events)
        assertFalse(ActiveChatTracker.shouldSuppressMessageNotification("dm_presence"))

        ActiveChatTracker.setAppForeground(false)
    }

    @Test
    fun `chat appearance enums and app icon options resolve safely`() {
        assertEquals(
            com.example.core.preferences.ChatBubbleShape.WAVE,
            com.example.core.preferences.ChatBubbleShape.fromCode("wave")
        )
        assertEquals(
            com.example.core.preferences.ChatBubbleShape.CLASSIC,
            com.example.core.preferences.ChatBubbleShape.fromCode("unknown")
        )
        assertEquals(
            com.example.core.preferences.ChatBubbleTheme.EMERALD,
            com.example.core.preferences.ChatBubbleTheme.fromCode("EMERALD")
        )
        assertEquals(
            com.example.core.preferences.ChatWallpaperPreset.STARLIGHT,
            com.example.core.preferences.ChatWallpaperPreset.fromCode("STARLIGHT")
        )
        assertEquals(
            com.example.core.preferences.AppIconOption.EMERALD,
            com.example.core.preferences.AppIconOption.fromCode("emerald")
        )
        assertEquals(5, com.example.core.preferences.AppIconOption.entries.size)
    }

    @Test
    fun `conversationScreen reply action shows banner and dispatches onSendReplyMessage`() {
        val dmConv = Conversation(
            id = "dm_reply",
            memberUids = listOf("u1", "u2"),
            memberNames = listOf("Nadia", "Karim"),
            title = "Karim",
            conversationKind = "DIRECT"
        )
        val original = ChatMessage(
            id = "m_orig",
            conversationId = "dm_reply",
            senderId = "u2",
            senderName = "Karim",
            body = "Meet at 8pm?",
            memberUids = listOf("u1", "u2")
        )
        val sentReplies = mutableListOf<Pair<String, String>>()

        composeTestRule.setContent {
            ProvideMomentaLocale(language = AppLanguage.EN) {
                MomentaTheme(isArabic = false, darkTheme = true) {
                    ConversationScreen(
                        isArabic = false,
                        currentUserId = "u1",
                        conversation = dmConv,
                        messages = listOf(original),
                        onBack = {},
                        onSendMessage = {},
                        onSendReplyMessage = { text, target ->
                            sentReplies.add(text to target.id)
                        }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chat_msg_m_orig").performClick()
        composeTestRule.onNodeWithTag("chat_reply_action_m_orig").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("chat_reply_banner").assertIsDisplayed()

        composeTestRule.onNodeWithTag("message_input").performTextInput("Sounds great!")
        composeTestRule.onNodeWithTag("send_message_btn").performClick()
        composeTestRule.waitForIdle()

        assertEquals(listOf("Sounds great!" to "m_orig"), sentReplies)
        composeTestRule.onNodeWithTag("chat_reply_banner").assertDoesNotExist()
    }

    @Test
    fun `settingsScreen renders selectable app icons and invokes callback`() {
        var pickedIcon: com.example.core.preferences.AppIconOption? = null
        composeTestRule.setContent {
            ProvideMomentaLocale(language = AppLanguage.EN) {
                MomentaTheme(isArabic = false, darkTheme = true) {
                    com.example.ui.screens.SettingsScreen(
                        isArabic = false,
                        currentLanguage = AppLanguage.EN,
                        languageMode = com.example.core.common.AppLanguageMode.EN,
                        themeMode = com.example.core.designsystem.ThemeMode.DARK,
                        profile = null,
                        privateInfo = null,
                        onBack = {},
                        onLanguageModeChange = {},
                        onThemeModeChange = {},
                        selectedAppIcon = com.example.core.preferences.AppIconOption.OBSIDIAN,
                        onAppIconChange = { pickedIcon = it },
                        onSaveProfile = { _, _, _, _, _ -> },
                        onSavePrivacy = { _, _, _ -> },
                        onSignOut = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_app_icon_emerald").assertIsDisplayed().performClick()
        assertEquals(com.example.core.preferences.AppIconOption.EMERALD, pickedIcon)
    }
}
