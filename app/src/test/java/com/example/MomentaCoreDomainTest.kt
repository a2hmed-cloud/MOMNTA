package com.example

import com.example.core.common.sanitizeFirestoreId
import com.example.domain.model.ArchiveConsentState
import com.example.domain.model.Contribution
import com.example.domain.model.Moment
import com.example.domain.model.MomentLifecycle
import com.example.domain.model.MomentType
import com.example.domain.model.MomentVisibility
import com.example.domain.model.ParticipationPermission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MomentaCoreDomainTest {

    @Test
    fun allSixMomentTypesArePresent() {
        assertEquals(6, MomentType.entries.size)
        assertTrue(MomentType.entries.containsAll(
            listOf(
                MomentType.EXPRESSION,
                MomentType.QUESTION,
                MomentType.CREATION,
                MomentType.DISCOVERY,
                MomentType.CHALLENGE,
                MomentType.GATHERING
            )
        ))
    }

    @Test
    fun lifecycleIncludesFullFiveStageProgression() {
        val stages = MomentLifecycle.entries.map { it.name }
        assertEquals(listOf("CREATED", "ACTIVE", "EVOLVING", "CLOSING", "ARCHIVED"), stages)
    }

    @Test
    fun mixedAccessEnumsRemainDecoupled() {
        assertEquals(4, MomentVisibility.entries.size)
        assertEquals(4, ParticipationPermission.entries.size)
        val viewOnlyMoment = Moment(
            visibility = MomentVisibility.PUBLIC.name,
            participation = ParticipationPermission.VIEW_ONLY.name
        )
        assertEquals(MomentVisibility.PUBLIC, viewOnlyMoment.visibilityEnum)
        assertEquals(ParticipationPermission.VIEW_ONLY, viewOnlyMoment.participationEnum)
    }

    @Test
    fun contributionDefaultsToPendingArchiveConsent() {
        val contrib = Contribution(authorId = "u1", body = "A reflection")
        assertEquals(ArchiveConsentState.PENDING, contrib.consentEnum)
    }

    @Test
    fun isRemixReflectsOriginMomentId() {
        val original = Moment(id = "m1", originMomentId = "")
        val remix = Moment(id = "m2", originMomentId = "m1", rippleGeneration = 1)
        assertFalse(original.isRemix)
        assertTrue(remix.isRemix)
    }

    @Test
    fun canonicalFirestoreIdSanitizesUnsafeCharacters() {
        assertEquals("alice_bob", sanitizeFirestoreId("alice_bob"))
        assertFalse(sanitizeFirestoreId("alice/bob..1").contains("/"))
    }
}
