package com.example

import com.example.core.common.buildMomentShareUrl
import com.example.core.common.extractMomentIdFromDeepLinkUri
import com.example.core.common.sanitizeFirestoreId
import com.example.data.repository.StorageUploadFailureReason
import com.example.data.repository.classifyStorageExceptionCode
import com.example.domain.model.ArchiveConsentState
import com.example.domain.model.Contribution
import com.example.domain.model.Moment
import com.example.domain.model.MomentLifecycle
import com.example.domain.model.MomentType
import com.example.domain.model.MomentVisibility
import com.example.domain.model.ParticipationPermission
import com.google.firebase.storage.StorageException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test
    fun deepLinkParserSupportsCustomSchemeAndVerifiedHttpsHost() {
        val expectedHost = "momnta.vercel.app"
        assertEquals(
            "m_123",
            extractMomentIdFromDeepLinkUri("momenta", "moment", listOf("m_123"), expectedHost)
        )
        assertEquals(
            "m_abc-9",
            extractMomentIdFromDeepLinkUri("https", expectedHost, listOf("moment", "m_abc-9"), expectedHost)
        )
        assertNull(
            extractMomentIdFromDeepLinkUri("https", "evil.example.com", listOf("moment", "m_1"), expectedHost)
        )
        assertNull(
            extractMomentIdFromDeepLinkUri("https", expectedHost, listOf("other", "m_1"), expectedHost)
        )
        assertNull(
            extractMomentIdFromDeepLinkUri("https", expectedHost, listOf("moment", "../secret"), expectedHost)
        )
        assertEquals(
            "https://momnta.vercel.app/moment/m_abc-9",
            buildMomentShareUrl("m_abc-9", "https://momnta.vercel.app/")
        )
        assertEquals(
            "https://momnta.vercel.app/moment/m_abc-9",
            buildMomentShareUrl("m_abc-9", "https://gen-lang-client-0450423666.web.app")
        )
        assertEquals(
            "https://momnta.vercel.app/moment/m_abc-9",
            buildMomentShareUrl("m_abc-9", "http://insecure.example.com")
        )
        assertEquals(
            "https://momnta.vercel.app/moment/m_abc-9",
            buildMomentShareUrl("m_abc-9", "")
        )
    }

    @Test
    fun storageExceptionClassifierMapsExplicitFailureCategories() {
        assertEquals(
            StorageUploadFailureReason.MISSING_BUCKET,
            classifyStorageExceptionCode(StorageException.ERROR_BUCKET_NOT_FOUND, "put_file").first
        )
        assertEquals(
            StorageUploadFailureReason.MISSING_OBJECT,
            classifyStorageExceptionCode(StorageException.ERROR_OBJECT_NOT_FOUND, "download_url").first
        )
        assertEquals(
            StorageUploadFailureReason.PERMISSION_DENIED,
            classifyStorageExceptionCode(StorageException.ERROR_NOT_AUTHORIZED, "put_file").first
        )
        assertEquals(
            StorageUploadFailureReason.UNAUTHENTICATED,
            classifyStorageExceptionCode(StorageException.ERROR_NOT_AUTHENTICATED, "put_file").first
        )
        assertEquals(
            StorageUploadFailureReason.NETWORK_ERROR,
            classifyStorageExceptionCode(StorageException.ERROR_RETRY_LIMIT_EXCEEDED, "put_file").first
        )
        assertEquals(
            StorageUploadFailureReason.DOWNLOAD_URL_FAILED,
            classifyStorageExceptionCode(StorageException.ERROR_UNKNOWN, "download_url").first
        )
    }

    @Test
    fun firestoreMediaUriBuildsAndValidatesStrictly() {
        val uri = com.example.data.repository.buildFirestoreMediaUri("moment_1", "media_abc")
        assertEquals("fs-media://moment_1/media_abc", uri)
        val parsed = com.example.data.repository.parseFirestoreMediaUri(uri)
        assertEquals("moment_1", parsed?.momentId)
        assertEquals("media_abc", parsed?.mediaId)
        assertNull(com.example.data.repository.parseFirestoreMediaUri("https://example.com/a.jpg"))
        assertNull(com.example.data.repository.parseFirestoreMediaUri("fs-media://../evil/media"))
        assertNull(com.example.data.repository.parseFirestoreMediaUri("fs-media://onlyone"))
    }
}
