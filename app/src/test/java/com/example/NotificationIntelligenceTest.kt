package com.example

import com.example.domain.model.AppNotification
import com.example.domain.notifications.InterestSignalType
import com.example.domain.notifications.InterestStrength
import com.example.domain.notifications.NotificationCategory
import com.example.domain.notifications.NotificationCategoryPref
import com.example.domain.notifications.NotificationFrequency
import com.example.domain.notifications.NotificationIntelligenceEngine
import com.example.domain.notifications.NotificationPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationIntelligenceTest {

    @Test
    fun singleOpen_neverTriggersInterestNotification() {
        val (score, count) = NotificationIntelligenceEngine.applySignal(
            previousScore = 0.0,
            previousCount = 0L,
            previousUpdatedMs = 0L,
            signal = InterestSignalType.OPEN,
            nowMs = 1_000_000L
        )
        assertEquals(1L, count)
        val strength = NotificationIntelligenceEngine.classifyInterest(score, count)
        assertEquals(InterestStrength.EMERGING, strength)
        assertFalse(NotificationIntelligenceEngine.isEligibleForInterestNotification(score, count))
    }

    @Test
    fun repeatedMeaningfulSignals_promoteToStrongInterest() {
        val now = 10_000_000L
        var score = 0.0
        var count = 0L
        listOf(
            InterestSignalType.RESONATE,
            InterestSignalType.SAVE,
            InterestSignalType.JOIN,
            InterestSignalType.CONTRIBUTE,
            InterestSignalType.RIPPLE
        ).forEach { sig ->
            val updated = NotificationIntelligenceEngine.applySignal(score, count, now, sig, now)
            score = updated.first
            count = updated.second
        }
        assertTrue(count >= 5L)
        assertEquals(InterestStrength.STRONG, NotificationIntelligenceEngine.classifyInterest(score, count))
        assertTrue(NotificationIntelligenceEngine.isEligibleForInterestNotification(score, count))
    }

    @Test
    fun decayedScore_halvesAfter14Days() {
        val fourteenDaysMs = 14L * 24L * 60L * 60L * 1000L
        val decayed = NotificationIntelligenceEngine.decayedScore(
            previousScore = 10.0,
            previousUpdatedMs = 1_000L,
            nowMs = 1_000L + fourteenDaysMs
        )
        assertEquals(5.0, decayed, 0.05)
    }

    @Test
    fun quietHours_wrapsAcrossMidnight() {
        val prefs = NotificationPreferences(
            quietHoursEnabled = true,
            quietStartHour = 22L,
            quietEndHour = 7L
        )
        assertTrue(NotificationIntelligenceEngine.isInQuietHours(23, prefs))
        assertTrue(NotificationIntelligenceEngine.isInQuietHours(2, prefs))
        assertFalse(NotificationIntelligenceEngine.isInQuietHours(12, prefs))
        assertFalse(NotificationIntelligenceEngine.isInQuietHours(7, prefs))
    }

    @Test
    fun evaluateEligibility_respectsCategoryToggleQuietHoursAndDailyCap() {
        val prefs = NotificationPreferences(
            quietHoursEnabled = true,
            quietStartHour = 22L,
            quietEndHour = 7L,
            maxDailyInterestPushes = 1L,
            rippleActivity = NotificationCategoryPref(
                pushEnabled = false,
                inAppEnabled = true,
                frequency = NotificationFrequency.GROUPED.name
            ),
            myMoments = NotificationCategoryPref(
                pushEnabled = true,
                inAppEnabled = true,
                frequency = NotificationFrequency.IMMEDIATE.name
            ),
            interestDiscovery = NotificationCategoryPref(
                pushEnabled = true,
                inAppEnabled = true,
                frequency = NotificationFrequency.IMMEDIATE.name
            )
        )
        val rippleEval = NotificationIntelligenceEngine.evaluateEligibility(
            category = NotificationCategory.RIPPLE_ACTIVITY,
            prefs = prefs,
            hourOfDay = 14,
            nowMs = 100_000_000L,
            lastSameGroupMs = null,
            sentInterestPushesToday = 0,
            alreadyExistsWithDedupKey = false
        )
        assertFalse(rippleEval.allowPush)
        assertTrue(rippleEval.allowInApp)

        val quietEval = NotificationIntelligenceEngine.evaluateEligibility(
            category = NotificationCategory.MY_MOMENTS,
            prefs = prefs,
            hourOfDay = 23,
            nowMs = 100_000_000L,
            lastSameGroupMs = null,
            sentInterestPushesToday = 0,
            alreadyExistsWithDedupKey = false
        )
        assertFalse(quietEval.allowPush)
        assertTrue(quietEval.allowInApp)

        val capEval = NotificationIntelligenceEngine.evaluateEligibility(
            category = NotificationCategory.INTEREST_DISCOVERY,
            prefs = prefs,
            hourOfDay = 14,
            nowMs = 100_000_000L,
            lastSameGroupMs = null,
            sentInterestPushesToday = 1,
            alreadyExistsWithDedupKey = false,
            interestStrength = InterestStrength.STRONG
        )
        assertFalse(capEval.allowPush)
        assertTrue(capEval.allowInApp)
    }

    @Test
    fun groupNotifications_mergesMatchingGroupKeysAndPreservesUnreadCount() {
        val items = listOf(
            AppNotification(id = "1", groupKey = "M_1_RIPPLE", title = "A", read = false),
            AppNotification(id = "2", groupKey = "M_1_RIPPLE", title = "B", read = true),
            AppNotification(id = "3", groupKey = "M_2_CONTRIB", title = "C", read = false)
        )
        val grouped = NotificationIntelligenceEngine.groupNotifications(items, groupingEnabled = true)
        assertEquals(2, grouped.size)
        val first = grouped.first { it.groupKey == "M_1_RIPPLE" }
        assertEquals(2, first.items.size)
        assertEquals(1, first.unreadCount)
    }
}
