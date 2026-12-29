package com.example

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.core.common.AppLanguage
import com.example.core.common.ProvideMomentaLocale
import com.example.core.designsystem.MomentaTheme
import com.example.core.preferences.ChatCategory
import com.example.core.preferences.ChatOrganizationState
import com.example.core.preferences.ResolvedChatPreview
import com.example.core.preferences.sortConversationsByRecent
import com.example.domain.model.AppNotification
import com.example.domain.model.ChatMessage
import com.example.domain.model.Conversation
import com.example.ui.components.selectInAppBannerCandidate
import com.example.ui.screens.ChatsScreen
import com.example.ui.screens.ConversationScreen
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChatInboxAndBannerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun unreadCountFor_returnsPerUserCountAndClampsNegatives() {
        val conv = Conversation(
            id = "dm_a_b",
            memberUids = listOf("a", "b"),
            unreadCounts = mapOf("a" to 3L, "b" to -2L)
        )
        assertEquals(3L, conv.unreadCountFor("a"))
        assertEquals(0L, conv.unreadCountFor("b"))
        assertEquals(0L, conv.unreadCountFor("c"))
        assertEquals(0L, conv.unreadCountFor(""))
    }

    @Test
    fun sortConversationsByRecent_ordersByUpdatedAtDescThenCreatedAtDesc() {
        val oldConv = Conversation(
            id = "old",
            updatedAt = Timestamp(Date(1_000L)),
            createdAt = Timestamp(Date(500L))
        )
        val newestConv = Conversation(
            id = "newest",
            updatedAt = Timestamp(Date(5_000L)),
            createdAt = Timestamp(Date(200L))
        )
        val tieOlder = Conversation(
            id = "tie_older",
            updatedAt = Timestamp(Date(3_000L)),
            createdAt = Timestamp(Date(100L))
        )
        val tieNewer = Conversation(
            id = "tie_newer",
            updatedAt = Timestamp(Date(3_000L)),
            createdAt = Timestamp(Date(900L))
        )

        val sorted = sortConversationsByRecent(listOf(oldConv, tieOlder, newestConv, tieNewer))
        assertEquals(listOf("newest", "tie_newer", "tie_older", "old"), sorted.map { it.id })
    }

    @Test
    fun isTimestampFresh_respectsOnlineWindowAndClockSkew() {
        val now = 200_000L
        assertTrue(Conversation.isTimestampFresh(Timestamp(Date(now - 30_000L)), nowMs = now))
        assertTrue(Conversation.isTimestampFresh(Timestamp(Date(now + 10_000L)), nowMs = now))
        assertFalse(Conversation.isTimestampFresh(Timestamp(Date(now - 180_000L)), nowMs = now))
        assertFalse(Conversation.isTimestampFresh(Timestamp(Date(now + 60_000L)), nowMs = now))
        assertFalse(Conversation.isTimestampFresh(null, nowMs = now))
    }

    @Test
    fun chatOrganizationState_jsonRoundTripAndNicknameResolution() {
        val dm = Conversation(
            id = "dm_me_peer1",
            memberUids = listOf("me", "peer1"),
            memberNames = listOf("Ahmed", "Sara"),
            conversationKind = "DIRECT",
            title = "Sara"
        )
        val group = Conversation(
            id = "grp_work",
            memberUids = listOf("me", "peer1", "peer2"),
            memberNames = listOf("Ahmed", "Sara", "Omar"),
            conversationKind = "GROUP",
            title = "Project Team"
        )
        val original = ChatOrganizationState(
            categories = listOf(ChatCategory("cat_1", "Work"), ChatCategory("cat_2", "Family")),
            conversationCategories = mapOf(
                "dm_me_peer1" to "cat_1",
                "grp_work" to "deleted_cat"
            ),
            nicknames = mapOf(
                "peer1" to "Sara (Design)",
                "grp_work" to "Design Squad"
            )
        )

        val restored = ChatOrganizationState.fromJsonString(original.toJsonString())
        assertEquals(2, restored.categories.size)
        assertEquals("cat_1", restored.categoryFor("dm_me_peer1"))
        // Orphaned category assignment is dropped during deserialization.
        assertNull(restored.categoryFor("grp_work"))
        assertEquals("Sara (Design)", restored.resolveDisplayTitle(dm, "me"))
        assertEquals("Design Squad", restored.resolveDisplayTitle(group, "me"))

        val withoutNick = restored.copy(nicknames = emptyMap())
        assertEquals("Sara", withoutNick.resolveDisplayTitle(dm, "me"))
        assertEquals("Project Team", withoutNick.resolveDisplayTitle(group, "me"))
    }

    @Test
    fun selectInAppBannerCandidate_filtersByKindActiveChatAndSessionWatermark() {
        val sessionStart = 100_000L
        val oldMsg = AppNotification(
            id = "n_old",
            kind = "MESSAGE",
            targetId = "conv_1",
            read = false,
            createdAt = Timestamp(Date(50_000L))
        )
        val resonated = AppNotification(
            id = "n_res",
            kind = "RESONATED",
            targetId = "m_1",
            read = false,
            createdAt = Timestamp(Date(110_000L))
        )
        val activeChatMsg = AppNotification(
            id = "n_active",
            kind = "MESSAGE",
            targetId = "conv_open",
            read = false,
            createdAt = Timestamp(Date(120_000L))
        )
        val otherChatMsg = AppNotification(
            id = "n_other",
            kind = "MESSAGE",
            targetId = "conv_2",
            read = false,
            createdAt = Timestamp(Date(130_000L))
        )
        val connReq = AppNotification(
            id = "n_req",
            kind = "CONNECTION_REQUEST",
            targetId = "peer_9",
            read = false,
            createdAt = Timestamp(Date(140_000L))
        )

        // When app is backgrounded, no banner should be shown.
        assertNull(
            selectInAppBannerCandidate(
                notifications = listOf(otherChatMsg, connReq),
                seenIds = emptySet(),
                sessionStartedAtMs = sessionStart,
                activeConversationId = null,
                appInForeground = false
            )
        )

        // Ignores old message, non-message/non-request kinds, and active chat message.
        assertNull(
            selectInAppBannerCandidate(
                notifications = listOf(oldMsg, resonated, activeChatMsg),
                seenIds = emptySet(),
                sessionStartedAtMs = sessionStart,
                activeConversationId = "conv_open",
                appInForeground = true
            )
        )

        // Picks newest eligible notification (CONNECTION_REQUEST over older MESSAGE).
        val first = selectInAppBannerCandidate(
            notifications = listOf(oldMsg, resonated, activeChatMsg, otherChatMsg, connReq),
            seenIds = emptySet(),
            sessionStartedAtMs = sessionStart,
            activeConversationId = "conv_open",
            appInForeground = true
        )
        assertNotNull(first)
        assertEquals("n_req", first?.id)

        // Once n_req is seen, picks the unread message from the non-active chat.
        val second = selectInAppBannerCandidate(
            notifications = listOf(oldMsg, resonated, activeChatMsg, otherChatMsg, connReq),
            seenIds = setOf("n_req"),
            sessionStartedAtMs = sessionStart,
            activeConversationId = "conv_open",
            appInForeground = true
        )
        assertEquals("n_other", second?.id)
    }

    @Test
    fun chatsScreen_rendersSeparatedInboxWithUnreadBadgeAndOpensConversation() {
        val conv = Conversation(
            id = "dm_me_sara",
            memberUids = listOf("me", "sara"),
            memberNames = listOf("Ahmed", "Sara"),
            conversationKind = "DIRECT",
            title = "Sara",
            unreadCounts = mapOf("me" to 4L),
            updatedAt = Timestamp(Date(50_000L))
        )
        val openedConvs = mutableListOf<String>()

        composeTestRule.setContent {
            ProvideMomentaLocale(language = AppLanguage.EN) {
                MomentaTheme(isArabic = false, darkTheme = true) {
                    ChatsScreen(
                        isArabic = false,
                        currentUserId = "me",
                        connections = emptyList(),
                        blocks = emptyList(),
                        conversations = listOf(conv),
                        onMessageUser = { _, _ -> },
                        onOpenConversation = { openedConvs.add(it) },
                        chatOrganization = ChatOrganizationState(
                            nicknames = mapOf("sara" to "Sara Studio")
                        ),
                        chatPreviews = mapOf(
                            "dm_me_sara" to ResolvedChatPreview(
                                conversationId = "dm_me_sara",
                                messageId = "m_last",
                                updatedAtMs = 50_000L,
                                senderId = "sara",
                                senderName = "Sara",
                                isFromMe = false,
                                messageType = "TEXT",
                                mediaKind = "",
                                sharedMomentTitle = "",
                                text = "See you at 5!"
                            )
                        )
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Sara Studio").assertIsDisplayed()
        composeTestRule.onNodeWithText("See you at 5!").assertIsDisplayed()
        composeTestRule.onNodeWithTag("conversation_unread_badge_dm_me_sara", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("conversation_row_dm_me_sara").performClick()
        assertEquals(listOf("dm_me_sara"), openedConvs)
    }

    @Test
    fun conversationScreen_autoScrollsToLatestIncomingMessageWhenWindowSizeStaysConstant() {
        val conv = Conversation(
            id = "dm_me_peer",
            memberUids = listOf("me", "peer"),
            memberNames = listOf("Ahmed", "Karim"),
            conversationKind = "DIRECT",
            title = "Karim"
        )
        val initialWindow = (1..20).map { idx ->
            ChatMessage(
                id = "msg_$idx",
                clientMessageId = "c_$idx",
                conversationId = conv.id,
                senderId = "peer",
                senderName = "Karim",
                body = "Message #$idx from Karim",
                createdAt = Timestamp(Date(idx * 1_000L))
            )
        }
        val messagesState = mutableStateOf(initialWindow)

        composeTestRule.setContent {
            ProvideMomentaLocale(language = AppLanguage.EN) {
                MomentaTheme(isArabic = false, darkTheme = true) {
                    ConversationScreen(
                        isArabic = false,
                        currentUserId = "me",
                        conversation = conv,
                        messages = messagesState.value,
                        onBack = {},
                        onSendMessage = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chat_msg_c_20").assertIsDisplayed()

        // Simulate a new incoming message pushing msg_1 out of the 20-item paginated window (size remains 20)
        val shiftedWindow = initialWindow.drop(1) + ChatMessage(
            id = "msg_21",
            clientMessageId = "c_21",
            conversationId = conv.id,
            senderId = "peer",
            senderName = "Karim",
            body = "Brand new message #21",
            createdAt = Timestamp(Date(21_000L))
        )
        composeTestRule.runOnUiThread {
            messagesState.value = shiftedWindow
        }
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.advanceTimeBy(600L)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("chat_msg_c_21").assertIsDisplayed()
        composeTestRule.onNodeWithText("Brand new message #21").assertIsDisplayed()
    }
}
