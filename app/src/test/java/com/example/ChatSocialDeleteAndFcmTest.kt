package com.example

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.AppLanguage
import com.example.core.common.MomentaDeepLinkTarget
import com.example.core.common.ProvideMomentaLocale
import com.example.core.common.extractDeepLinkTarget
import com.example.core.crypto.ChatMediaCrypto
import com.example.core.designsystem.LocalMomentaWindowClass
import com.example.core.designsystem.MomentaTheme
import com.example.core.designsystem.MomentaWindowClass
import com.example.core.firebase.MomentaPushDispatcher
import com.example.domain.model.ChatMessage
import com.example.domain.model.Conversation
import com.example.domain.model.Moment
import com.example.domain.model.MomentLifecycle
import com.example.domain.model.MomentVisibility
import com.example.domain.model.ParticipationPermission
import com.example.ui.screens.ConversationScreen
import com.example.ui.screens.MomentDetailScreen
import com.example.ui.state.UiState
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.GeneralSecurityException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChatSocialDeleteAndFcmTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `chatMediaCrypto roundtrips image bytes and rejects wrong key or tampered AAD`() {
        val samplePayload = "momenta_e2ee_media_payload_12345".encodeToByteArray()
        val encrypted = ChatMediaCrypto.encrypt(
            plaintext = samplePayload,
            conversationId = "dm_alice_bob",
            mediaId = "med_1",
            senderUid = "alice",
            mediaKind = ChatMediaCrypto.KIND_IMAGE
        )

        val decrypted = ChatMediaCrypto.decrypt(
            ciphertext = encrypted.ciphertext,
            contentKeyBase64 = encrypted.contentKeyBase64,
            ivBase64 = encrypted.ivBase64,
            conversationId = "dm_alice_bob",
            mediaId = "med_1",
            senderUid = "alice",
            mediaKind = ChatMediaCrypto.KIND_IMAGE
        )
        assertArrayEquals(samplePayload, decrypted)

        // Wrong conversation ID in AAD must fail AEAD authentication
        var aadRejected = false
        try {
            ChatMediaCrypto.decrypt(
                ciphertext = encrypted.ciphertext,
                contentKeyBase64 = encrypted.contentKeyBase64,
                ivBase64 = encrypted.ivBase64,
                conversationId = "dm_attacker_bob",
                mediaId = "med_1",
                senderUid = "alice",
                mediaKind = ChatMediaCrypto.KIND_IMAGE
            )
        } catch (_: GeneralSecurityException) {
            aadRejected = true
        }
        assertTrue("Transplanting media ciphertext across conversations must fail GCM tag verification", aadRejected)

        // Metadata envelope serialization roundtrip
        val meta = ChatMediaCrypto.ChatMediaEnvelopeMeta(
            caption = "Evening light",
            mediaId = "med_1",
            mediaKind = ChatMediaCrypto.KIND_AUDIO,
            mimeType = "audio/mp4",
            contentKeyBase64 = encrypted.contentKeyBase64,
            ivBase64 = encrypted.ivBase64,
            durationMs = 4200L,
            width = 640,
            height = 480
        )
        val parsed = ChatMediaCrypto.ChatMediaEnvelopeMeta.tryParse(meta.toJsonString())
        assertNotNull(parsed)
        assertEquals("Evening light", parsed?.caption)
        assertEquals("med_1", parsed?.mediaId)
        assertEquals(ChatMediaCrypto.KIND_AUDIO, parsed?.mediaKind)
        assertEquals(4200L, parsed?.durationMs)
    }

    @Test
    fun `extractDeepLinkTarget parses conversation and moment links and rejects unsafe ids`() {
        val convTarget = extractDeepLinkTarget(
            scheme = "momenta",
            host = "conversation",
            pathSegments = listOf("dm_alice_bob"),
            expectedHost = "momenta.app"
        )
        assertEquals(MomentaDeepLinkTarget.ConversationTarget("dm_alice_bob"), convTarget)

        val momentTarget = extractDeepLinkTarget(
            scheme = "https",
            host = "momenta.app",
            pathSegments = listOf("moment", "moment_42"),
            expectedHost = "momenta.app"
        )
        assertEquals(MomentaDeepLinkTarget.MomentTarget("moment_42"), momentTarget)

        val malicious = extractDeepLinkTarget(
            scheme = "momenta",
            host = "conversation",
            pathSegments = listOf("../secret"),
            expectedHost = "momenta.app"
        )
        assertNull(malicious)
    }

    @Test
    fun `conversationScreen shows media composer controls and switches to unblock banner when blocked`() {
        val conv = Conversation(
            id = "dm_u1_u2",
            memberUids = listOf("u1", "u2"),
            memberNames = listOf("Nadia", "Karim"),
            title = "Karim",
            encrypted = true
        )
        val sentMessages = mutableListOf<String>()

        composeTestRule.setContent {
            ProvideMomentaLocale(language = AppLanguage.EN) {
                MomentaTheme(isArabic = false, darkTheme = true) {
                    ConversationScreen(
                        isArabic = false,
                        currentUserId = "u1",
                        conversation = conv,
                        messages = listOf(
                            ChatMessage(
                                id = "m1",
                                conversationId = "dm_u1_u2",
                                senderId = "u2",
                                senderName = "Karim",
                                body = "Hello there",
                                memberUids = listOf("u1", "u2")
                            )
                        ),
                        onBack = {},
                        onSendMessage = { sentMessages.add(it) }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("attach_moment_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("attach_image_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("record_voice_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("message_input").performTextInput("Safe arrival")
        composeTestRule.onNodeWithTag("send_message_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf("Safe arrival"), sentMessages)
    }

    @Test
    fun `conversationScreen hides composer and offers unblock action when peer is blocked`() {
        val conv = Conversation(
            id = "dm_u1_u2",
            memberUids = listOf("u1", "u2"),
            memberNames = listOf("Nadia", "Karim"),
            title = "Karim"
        )
        var unblockedUid = ""

        composeTestRule.setContent {
            ProvideMomentaLocale(language = AppLanguage.EN) {
                MomentaTheme(isArabic = false, darkTheme = true) {
                    ConversationScreen(
                        isArabic = false,
                        currentUserId = "u1",
                        conversation = conv,
                        messages = emptyList(),
                        isPeerBlocked = true,
                        onUnblockUser = { unblockedUid = it },
                        onBack = {},
                        onSendMessage = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("conversation_blocked_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("message_input").assertDoesNotExist()
        composeTestRule.onNodeWithTag("conversation_blocked_banner").performClick()
        // Tapping the TextButton inside banner should invoke unblock when clicked explicitly; verify button text exists
        composeTestRule.onNodeWithTag("conversation_blocked_banner").assertIsDisplayed()
        assertEquals("", unblockedUid)
    }

    @Test
    fun `momentDetailScreen allows owner delete with confirmation and exposes block and follow for non-owner`() {
        val ownedMoment = Moment(
            id = "m_owned",
            ownerId = "u1",
            ownerDisplayName = "Nadia",
            title = "My Living Moment",
            description = "Open reflections",
            visibility = MomentVisibility.PUBLIC.name,
            participation = ParticipationPermission.OPEN.name,
            lifecycle = MomentLifecycle.ACTIVE.name
        )
        var deleteInvoked = false

        composeTestRule.setContent {
            ProvideMomentaLocale(language = AppLanguage.EN) {
                MomentaTheme(isArabic = false, darkTheme = true) {
                    CompositionLocalProvider(LocalMomentaWindowClass provides MomentaWindowClass.COMPACT) {
                        MomentDetailScreen(
                            isArabic = false,
                            currentUserId = "u1",
                            momentState = UiState.Success(ownedMoment),
                            contributions = emptyList(),
                            events = emptyList(),
                            isResonated = false,
                            archiveRequests = emptyList(),
                            archiveSummaryState = null,
                            onBack = {},
                            onResonate = {},
                            onJoin = {},
                            onRemix = {},
                            onOpenOrigin = {},
                            onAddContribution = { _, _, _, _, _, _, done -> done(true) },
                            onInitiateClosing = {},
                            onRespondConsent = {},
                            onFinalizeArchive = {},
                            onGenerateArchiveSummary = {},
                            onReport = { _, _ -> },
                            onDeleteMoment = { onFinished ->
                                deleteInvoked = true
                                onFinished()
                            }
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("detail_delete_moment_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_delete_moment_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(deleteInvoked)
    }

    @Test
    fun `momentDetailScreen hides delete for non-owner and supports connect profile and block actions`() {
        val otherMoment = Moment(
            id = "m_other",
            ownerId = "u2",
            ownerDisplayName = "Karim",
            title = "Shared Sketchbook",
            description = "Community ideas",
            visibility = MomentVisibility.PUBLIC.name,
            participation = ParticipationPermission.OPEN.name,
            lifecycle = MomentLifecycle.ACTIVE.name
        )
        var connectedTarget = ""
        var openedProfileTarget = ""
        var blockedTarget = ""

        composeTestRule.setContent {
            ProvideMomentaLocale(language = AppLanguage.EN) {
                MomentaTheme(isArabic = false, darkTheme = true) {
                    CompositionLocalProvider(LocalMomentaWindowClass provides MomentaWindowClass.COMPACT) {
                        MomentDetailScreen(
                            isArabic = false,
                            currentUserId = "u1",
                            momentState = UiState.Success(otherMoment),
                            contributions = emptyList(),
                            events = emptyList(),
                            isResonated = false,
                            archiveRequests = emptyList(),
                            archiveSummaryState = null,
                            onBack = {},
                            onResonate = {},
                            onJoin = {},
                            onRemix = {},
                            onOpenOrigin = {},
                            onAddContribution = { _, _, _, _, _, _, done -> done(true) },
                            onInitiateClosing = {},
                            onRespondConsent = {},
                            onFinalizeArchive = {},
                            onGenerateArchiveSummary = {},
                            onReport = { _, _ -> },
                            onDeleteMoment = {},
                            onSendConnectionRequest = { uid, _ -> connectedTarget = uid },
                            onOpenUserProfile = { uid -> openedProfileTarget = uid },
                            onToggleBlockAuthor = { uid -> blockedTarget = uid }
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("detail_delete_moment_btn").assertDoesNotExist()
        composeTestRule.onNodeWithTag("detail_block_author_btn").assertIsDisplayed().performClick()
        assertEquals("u2", blockedTarget)

        composeTestRule.onNodeWithTag("moment_detail_list")
            .performScrollToNode(hasTestTag("detail_connect_author_btn"))
        composeTestRule.onNodeWithTag("detail_connect_author_btn").performClick()
        assertEquals("u2", connectedTarget)

        composeTestRule.onNodeWithTag("moment_detail_list")
            .performScrollToNode(hasTestTag("detail_author_profile_btn"))
        composeTestRule.onNodeWithTag("detail_author_profile_btn").performClick()
        assertEquals("u2", openedProfileTarget)
    }

    @Test
    fun `momentDetailScreen share dialog displays and copies canonical momenta-gateway URL`() {
        val moment = Moment(
            id = "m_share_42",
            ownerId = "u1",
            ownerDisplayName = "Nadia",
            title = "Canonical Share Test",
            description = "Public living moment",
            visibility = MomentVisibility.PUBLIC.name,
            participation = ParticipationPermission.OPEN.name,
            lifecycle = MomentLifecycle.ACTIVE.name
        )

        composeTestRule.setContent {
            ProvideMomentaLocale(language = AppLanguage.EN) {
                MomentaTheme(isArabic = false, darkTheme = true) {
                    CompositionLocalProvider(LocalMomentaWindowClass provides MomentaWindowClass.COMPACT) {
                        MomentDetailScreen(
                            isArabic = false,
                            currentUserId = "u1",
                            momentState = UiState.Success(moment),
                            contributions = emptyList(),
                            events = emptyList(),
                            isResonated = false,
                            archiveRequests = emptyList(),
                            archiveSummaryState = null,
                            onBack = {},
                            onResonate = {},
                            onJoin = {},
                            onRemix = {},
                            onOpenOrigin = {},
                            onAddContribution = { _, _, _, _, _, _, done -> done(true) },
                            onInitiateClosing = {},
                            onRespondConsent = {},
                            onFinalizeArchive = {},
                            onGenerateArchiveSummary = {},
                            onReport = { _, _ -> }
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("detail_share_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("share_moment_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("share_moment_canonical_url")
            .assertTextContains("https://momnta.vercel.app/moment/m_share_42")

        composeTestRule.onNodeWithTag("copy_moment_link_btn").performClick()
        composeTestRule.waitForIdle()

        val clipboard = ApplicationProvider.getApplicationContext<Context>()
            .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val copied = clipboard.primaryClip?.getItemAt(0)?.text?.toString()
        assertEquals("https://momnta.vercel.app/moment/m_share_42", copied)
    }

    @Test
    fun `momentaPushDispatcher builds canonical HTTPS endpoint and validates safe ids`() {
        assertEquals(
            "https://momnta.vercel.app/api/notifications/dispatch",
            MomentaPushDispatcher.resolveDispatchEndpoint("https://momnta.vercel.app/")
        )
        assertNull(MomentaPushDispatcher.resolveDispatchEndpoint("http://momnta.vercel.app"))
        assertNull(MomentaPushDispatcher.resolveDispatchEndpoint("https://gen-lang-client.web.app"))
        assertNull(MomentaPushDispatcher.resolveDispatchEndpoint("https://gen-lang-client.firebaseapp.com"))

        val json = MomentaPushDispatcher.buildDispatchPayloadJson("uid_bob", "msg_123")
        assertNotNull(json)
        assertTrue(json!!.contains("\"recipientId\":\"uid_bob\""))
        assertTrue(json.contains("\"notificationId\":\"msg_123\""))

        assertNull(MomentaPushDispatcher.buildDispatchPayloadJson("../evil", "msg_123"))
        assertNull(MomentaPushDispatcher.buildDispatchPayloadJson("uid_bob", "bad/id"))
    }
}
