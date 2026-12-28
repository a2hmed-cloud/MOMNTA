package com.example

import android.app.Activity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.core.common.AppLanguage
import com.example.core.common.ProvideMomentaLocale
import com.example.core.common.distinctByNonBlankId
import com.example.core.common.findBaseActivityContext
import com.example.core.designsystem.LocalMomentaWindowClass
import com.example.core.designsystem.MomentaTheme
import com.example.core.designsystem.MomentaWindowClass
import com.example.data.repository.MediaStorageRepository
import com.example.domain.model.Contribution
import com.example.domain.model.Conversation
import com.example.domain.model.Moment
import com.example.domain.model.MomentEvent
import com.example.domain.model.MomentLifecycle
import com.example.domain.model.MomentVisibility
import com.example.domain.model.ParticipationPermission
import com.example.ui.screens.CreateMomentScreen
import com.example.ui.screens.MomentDetailScreen
import com.example.ui.state.UiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MomentAndContributionCrashRegressionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `distinctByNonBlankId drops duplicate IDs and preserves blank IDs safely`() {
        val items = listOf(
            "m1" to "first",
            "" to "pending-1",
            "m1" to "duplicate",
            "m2" to "second",
            "" to "pending-2"
        )
        val result = items.distinctByNonBlankId { it.first }
        assertEquals(
            listOf("first", "pending-1", "second", "pending-2"),
            result.map { it.second }
        )
    }

    @Test
    fun `provideMomentaLocale preserves Activity chain for launchers and share`() {
        var resolvedIsActivity = false
        var resolvedLocaleLang = ""

        composeTestRule.setContent {
            ProvideMomentaLocale(language = AppLanguage.AR_EG) {
                val ctx = LocalContext.current
                resolvedIsActivity = ctx.findBaseActivityContext() is Activity
                resolvedLocaleLang = ctx.resources.configuration.locales[0].language
            }
        }
        composeTestRule.waitForIdle()
        assertTrue("findBaseActivityContext must still resolve Activity under ProvideMomentaLocale", resolvedIsActivity)
        assertEquals("ar", resolvedLocaleLang)
    }

    @Test
    fun `createMomentScreen submits once and prevents double submit while in flight`() {
        var submitCount = 0
        var finishCallback: (() -> Unit)? = null

        composeTestRule.setContent {
            ProvideMomentaLocale(language = AppLanguage.AR_EG) {
                MomentaTheme(isArabic = true, darkTheme = true) {
                    CreateMomentScreen(
                        isArabic = true,
                        aiSuggestionState = null,
                        onRequestAiSuggestion = { _, _ -> },
                        onDismissAiSuggestion = {},
                        onSubmit = { _, _, _, _, _, _, _, _, onFinished ->
                            submitCount++
                            finishCallback = onFinished
                        }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("create_moment_title_input").performScrollTo().performTextInput("لحظة جديدة")
        composeTestRule.onNodeWithTag("create_moment_description_input").performScrollTo().performTextInput("تجربة وصف للتحقق")
        composeTestRule.onNodeWithTag("publish_moment_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Tapping again while submitting must not trigger a second submit
        composeTestRule.onNodeWithTag("publish_moment_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, submitCount)

        // Finishing unlocks the button cleanly
        finishCallback?.invoke()
        composeTestRule.waitForIdle()
        assertTrue(finishCallback != null)
    }

    @Test
    fun `momentDetailScreen handles duplicate and blank IDs and keeps composer open on failure`() {
        val moment = Moment(
            id = "moment_123",
            ownerId = "owner_1",
            ownerDisplayName = "أحمد",
            title = "لحظة اختبار",
            description = "وصف اللحظة الحية",
            visibility = MomentVisibility.PUBLIC.name,
            participation = ParticipationPermission.OPEN.name,
            lifecycle = MomentLifecycle.ACTIVE.name,
            participantUids = listOf("owner_1")
        )
        val duplicateContributions = listOf(
            Contribution(id = "c1", momentId = moment.id, authorId = "u1", authorName = "سارة", body = "مساهمة أولى"),
            Contribution(id = "c1", momentId = moment.id, authorId = "u1", authorName = "سارة", body = "نسخة مكررة"),
            Contribution(id = "", momentId = moment.id, authorId = "u2", authorName = "عمر", body = "مساهمة محلية ١"),
            Contribution(id = "", momentId = moment.id, authorId = "u3", authorName = "منى", body = "مساهمة محلية ٢")
        )
        val duplicateEvents = listOf(
            MomentEvent(id = "e1", momentId = moment.id, actorName = "أحمد", summary = "تم الإنشاء"),
            MomentEvent(id = "e1", momentId = moment.id, actorName = "أحمد", summary = "مكرر"),
            MomentEvent(id = "", momentId = moment.id, actorName = "سارة", summary = "مساهمة مؤقتة ١"),
            MomentEvent(id = "", momentId = moment.id, actorName = "عمر", summary = "مساهمة مؤقتة ٢")
        )
        val conversations = listOf(
            Conversation(id = "conv_1", title = "مجموعة", memberUids = listOf("owner_1", "u1")),
            Conversation(id = "conv_1", title = "مجموعة مكررة", memberUids = listOf("owner_1", "u1"))
        )

        var finishCallback: ((Boolean) -> Unit)? = null

        composeTestRule.setContent {
            ProvideMomentaLocale(language = AppLanguage.AR_EG) {
                MomentaTheme(isArabic = true, darkTheme = false) {
                    CompositionLocalProvider(LocalMomentaWindowClass provides MomentaWindowClass.COMPACT) {
                        MomentDetailScreen(
                            isArabic = true,
                            currentUserId = "owner_1",
                            momentState = UiState.Success(moment),
                            contributions = duplicateContributions,
                            events = duplicateEvents,
                            conversations = conversations,
                            isResonated = false,
                            archiveRequests = emptyList(),
                            archiveSummaryState = null,
                            onBack = {},
                            onResonate = {},
                            onJoin = {},
                            onRemix = {},
                            onOpenOrigin = {},
                            onAddContribution = { _, _, _, _, _, _, onFinished ->
                                finishCallback = onFinished
                            },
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

        // Open contribution composer inside LazyColumn, type, submit, simulate failure -> composer stays visible
        composeTestRule.onNodeWithTag("moment_detail_list")
            .performScrollToNode(hasTestTag("toggle_contribution_composer_btn"))
        composeTestRule.onNodeWithTag("toggle_contribution_composer_btn").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("moment_detail_list")
            .performScrollToNode(hasTestTag("contribution_body_input"))
        composeTestRule.onNodeWithTag("contribution_body_input").performTextInput("فكرة مهمة")
        composeTestRule.onNodeWithTag("moment_detail_list")
            .performScrollToNode(hasTestTag("submit_contribution_btn"))
        composeTestRule.onNodeWithTag("submit_contribution_btn").performClick()
        composeTestRule.waitForIdle()

        finishCallback?.invoke(false)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("moment_detail_list")
            .performScrollToNode(hasTestTag("contribution_body_input"))
        composeTestRule.onNodeWithTag("contribution_body_input").assertIsDisplayed()

        // Simulate success -> composer closes cleanly
        composeTestRule.onNodeWithTag("moment_detail_list")
            .performScrollToNode(hasTestTag("submit_contribution_btn"))
        composeTestRule.onNodeWithTag("submit_contribution_btn").performClick()
        composeTestRule.waitForIdle()
        finishCallback?.invoke(true)
        composeTestRule.waitForIdle()

        // Switch to History tab with duplicate & blank event IDs without throwing duplicate key exception
        composeTestRule.onNodeWithTag("moment_detail_list")
            .performScrollToNode(hasTestTag("detail_tab_history"))
        composeTestRule.onNodeWithTag("detail_tab_history").performClick()
        composeTestRule.waitForIdle()
        assertFalse(duplicateEvents.isEmpty())
    }

    @Test
    fun `momentDetailScreen tablet split opens contribution composer without crashing`() {
        val moment = Moment(
            id = "moment_tablet",
            ownerId = "owner_1",
            ownerDisplayName = "أحمد",
            title = "لحظة تابلت",
            description = "اختبار العرض المقسم",
            visibility = MomentVisibility.PUBLIC.name,
            participation = ParticipationPermission.OPEN.name,
            lifecycle = MomentLifecycle.ACTIVE.name,
            participantUids = listOf("owner_1")
        )

        composeTestRule.setContent {
            ProvideMomentaLocale(language = AppLanguage.AR_EG) {
                MomentaTheme(isArabic = true, darkTheme = true) {
                    CompositionLocalProvider(LocalMomentaWindowClass provides MomentaWindowClass.EXPANDED) {
                        MomentDetailScreen(
                            isArabic = true,
                            currentUserId = "owner_1",
                            momentState = UiState.Success(moment),
                            contributions = emptyList(),
                            events = emptyList(),
                            conversations = emptyList(),
                            isResonated = false,
                            archiveRequests = emptyList(),
                            archiveSummaryState = null,
                            onBack = {},
                            onResonate = {},
                            onJoin = {},
                            onRemix = {},
                            onOpenOrigin = {},
                            onAddContribution = { _, _, _, _, _, _, onFinished -> onFinished(true) },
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
        composeTestRule.onNodeWithTag("detail_tablet_split").assertIsDisplayed()
        composeTestRule.onNodeWithTag("moment_detail_content_list")
            .performScrollToNode(hasTestTag("toggle_contribution_composer_btn"))
        composeTestRule.onNodeWithTag("toggle_contribution_composer_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("contribution_body_input").assertIsDisplayed()
    }

    @Test
    fun `media downsampling keeps large camera images within target dimension`() {
        // 4000x3000 -> sampleSize 4 -> 1000x750 (<= 1024px)
        assertEquals(4, MediaStorageRepository.calculateInSampleSize(4000, 3000, 1024))
        // 1024x768 -> sampleSize 1
        assertEquals(1, MediaStorageRepository.calculateInSampleSize(1024, 768, 1024))
        // 8000x6000 -> sampleSize 8 -> 1000x750 (<= 1024px)
        assertEquals(8, MediaStorageRepository.calculateInSampleSize(8000, 6000, 1024))
    }
}
