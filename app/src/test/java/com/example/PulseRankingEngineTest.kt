package com.example

import com.example.domain.model.Moment
import com.example.domain.model.MomentLifecycle
import com.example.domain.model.MomentType
import com.example.domain.model.PulseChannel
import com.example.domain.ranking.PulseRankingEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PulseRankingEngineTest {
    private val sampleMoments = listOf(
        Moment(
            id = "m1",
            ownerId = "u_arch",
            title = "Courtyard Light Study",
            description = "Exploring Architecture and shadow",
            type = MomentType.DISCOVERY.name,
            tags = listOf("Architecture", "Photography"),
            lifecycle = MomentLifecycle.EVOLVING.name,
            contributionCount = 4,
            participantCount = 3
        ),
        Moment(
            id = "m2",
            ownerId = "u_blocked",
            title = "Blocked Author Moment",
            description = "Should be hidden",
            type = MomentType.EXPRESSION.name,
            tags = listOf("Architecture")
        ),
        Moment(
            id = "m3",
            ownerId = "u_music",
            title = "Midnight Oud Improvisation",
            description = "Acoustic sound sketches",
            type = MomentType.CREATION.name,
            tags = listOf("Music & Sound"),
            originMomentId = "orig_1",
            originTitle = "Night Notes",
            rippleGeneration = 1,
            remixCount = 2
        )
    )

    @Test
    fun excludesBlockedUsers() {
        val ranked = PulseRankingEngine.rank(
            moments = sampleMoments,
            userInterests = listOf("Architecture"),
            channel = PulseChannel.FOR_YOU,
            currentUserId = "me",
            blockedIds = setOf("u_blocked")
        )
        assertFalse(ranked.any { it.moment.id == "m2" })
        assertEquals(2, ranked.size)
    }

    @Test
    fun aroundInterestsRanksMatchingTopicFirstWithExplanation() {
        val ranked = PulseRankingEngine.rank(
            moments = sampleMoments,
            userInterests = listOf("Architecture"),
            channel = PulseChannel.AROUND_INTERESTS,
            currentUserId = "me"
        )
        assertEquals("m1", ranked.first().moment.id)
        assertTrue(ranked.first().explanation(false).contains("Architecture"))
    }

    @Test
    fun unexpectedPrioritizesNovelTopicOutsideInterests() {
        val ranked = PulseRankingEngine.rank(
            moments = sampleMoments,
            userInterests = listOf("Architecture"),
            channel = PulseChannel.UNEXPECTED,
            currentUserId = "me",
            blockedIds = setOf("u_blocked")
        )
        assertEquals("m3", ranked.first().moment.id)
        assertTrue(ranked.first().explanation(true).isNotBlank())
    }
}
