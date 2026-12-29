package com.example.ui.state

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.firebase.isPureCancellation
import com.example.core.firebase.unwrapFirestoreError
import com.example.data.repository.MomentaContainer
import com.example.domain.model.ArchiveConsentState
import com.example.domain.model.ArchiveRequest
import com.example.domain.model.Contribution
import com.example.domain.model.ContributionContentType
import com.example.domain.model.Moment
import com.example.domain.model.MomentEvent
import com.example.domain.model.MomentVisibility
import com.example.domain.model.ParticipationPermission
import com.example.domain.notifications.InterestSignalType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MomentDetailViewModel(
    private val momentId: String,
    private val currentUserId: String,
    private val container: MomentaContainer
) : ViewModel() {

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _archiveSummaryState = MutableStateFlow<UiState<String>?>(null)
    val archiveSummaryState: StateFlow<UiState<String>?> = _archiveSummaryState.asStateFlow()

    private val _uploadProgress = MutableStateFlow<Float?>(null)
    val uploadProgress: StateFlow<Float?> = _uploadProgress.asStateFlow()

    val momentState: StateFlow<UiState<Moment?>> = container.momentRepository
        .observeMoment(momentId)
        .map<Moment?, UiState<Moment?>> { UiState.Success(it) }
        .catch { error ->
            if (error.isPureCancellation()) throw error
            emit(UiState.Error(error.unwrapFirestoreError().message ?: "Unable to access this Moment."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Loading)

    private val _contributionsPageSize = MutableStateFlow(10L)
    val contributionsPageSize: StateFlow<Long> = _contributionsPageSize.asStateFlow()

    private val _eventsPageSize = MutableStateFlow(10L)
    val eventsPageSize: StateFlow<Long> = _eventsPageSize.asStateFlow()

    val contributions: StateFlow<List<Contribution>> = _contributionsPageSize
        .flatMapLatest { limit -> container.momentRepository.observeContributions(momentId, limit) }
        .catch { error ->
            if (error.isPureCancellation()) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val events: StateFlow<List<MomentEvent>> = _eventsPageSize
        .flatMapLatest { limit -> container.momentRepository.observeEvents(momentId, limit) }
        .catch { error ->
            if (error.isPureCancellation()) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    fun loadMoreContributions() {
        _contributionsPageSize.value = (_contributionsPageSize.value + 10L).coerceAtMost(200L)
    }

    fun loadMoreEvents() {
        _eventsPageSize.value = (_eventsPageSize.value + 10L).coerceAtMost(150L)
    }

    val rippleBranches: StateFlow<List<Moment>> = container.momentRepository
        .observeRippleBranches(momentId)
        .catch { error ->
            if (error.isPureCancellation()) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    private val _lineagePageSize = MutableStateFlow(40L)
    val lineagePageSize: StateFlow<Long> = _lineagePageSize.asStateFlow()

    val rootMomentId: StateFlow<String> = momentState
        .map { state ->
            (state as? UiState.Success)?.data?.effectiveRootMomentId?.ifBlank { momentId } ?: momentId
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), momentId)

    val lineageMoments: StateFlow<List<Moment>> = kotlinx.coroutines.flow.combine(
        rootMomentId,
        _lineagePageSize
    ) { rootId, pageSize -> rootId to pageSize }
        .flatMapLatest { (rootId, pageSize) ->
            container.momentRepository.observeRippleLineage(rootId, pageSize)
        }
        .catch { error ->
            if (error.isPureCancellation()) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    fun loadMoreLineage() {
        _lineagePageSize.value = (_lineagePageSize.value + 40L).coerceAtMost(200L)
    }

    val isResonated: StateFlow<Boolean> = container.momentRepository
        .observeIsResonated(momentId, currentUserId)
        .catch { error ->
            if (error.isPureCancellation()) throw error
            emit(false)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), false)

    val archiveRequests: StateFlow<List<ArchiveRequest>> = momentState
        .flatMapLatest { state ->
            val moment = (state as? UiState.Success)?.data ?: return@flatMapLatest flowOf(emptyList())
            container.momentRepository.observeArchiveRequests(
                momentId = momentId,
                viewerId = currentUserId,
                isOwner = moment.ownerId == currentUserId
            )
        }
        .catch { error ->
            if (error.isPureCancellation()) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    fun clearFeedback() { _feedback.value = null }

    fun toggleResonance() {
        val moment = (momentState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            container.momentRepository.toggleResonance(moment, isResonated.value)
                .onSuccess { resonated ->
                    if (resonated) {
                        val topic = moment.tags.firstOrNull()?.takeIf { it.isNotBlank() } ?: moment.momentTypeEnum.labelEn
                        container.profileRepository.recordInterestSignal(topic, InterestSignalType.RESONATE)
                    }
                }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to update resonance." }
        }
    }

    fun joinMoment() {
        val moment = (momentState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            container.momentRepository.joinMoment(moment)
                .onSuccess {
                    val topic = moment.tags.firstOrNull()?.takeIf { it.isNotBlank() } ?: moment.momentTypeEnum.labelEn
                    container.profileRepository.recordInterestSignal(topic, InterestSignalType.JOIN)
                    _feedback.value = "You joined this Moment"
                }
                .onFailure { _feedback.value = it.localizedMessage ?: "Could not join." }
        }
    }

    fun submitContribution(
        authorName: String,
        authorPseudonym: String,
        contentType: ContributionContentType,
        body: String,
        linkUrl: String,
        imageUri: String,
        structuredPrompt: String,
        structuredAnswer: String,
        onAdded: () -> Unit,
        onFinished: (Boolean) -> Unit = {}
    ) {
        val moment = (momentState.value as? UiState.Success)?.data
        if (moment == null || moment.id.isBlank()) {
            _feedback.value = "Moment is not ready yet. Please try again."
            onFinished(false)
            return
        }
        viewModelScope.launch {
            var succeeded = false
            try {
                val resolvedImageUri = if (com.example.core.common.isLocalPickedImageUri(imageUri)) {
                    val parsedUri = runCatching { Uri.parse(imageUri) }.getOrNull()
                    if (parsedUri == null) {
                        _feedback.value = "Selected image could not be read. Please choose another photo."
                        return@launch
                    }
                    _uploadProgress.value = 0f
                    val upload = container.mediaStorageRepository.uploadContributionImage(
                        momentId = moment.id,
                        localUri = parsedUri,
                        onProgress = { _uploadProgress.value = it }
                    )
                    _uploadProgress.value = null
                    val uploaded = upload.getOrElse { err ->
                        _feedback.value = err.localizedMessage
                            ?: "Image upload unavailable. Try choosing a smaller photo."
                        return@launch
                    }
                    uploaded.downloadUrl
                } else {
                    imageUri
                }

                container.momentRepository.addContribution(
                    moment = moment,
                    authorName = authorName,
                    authorPseudonym = authorPseudonym,
                    contentType = contentType,
                    body = body,
                    linkUrl = linkUrl,
                    imageUri = resolvedImageUri,
                    structuredPrompt = structuredPrompt,
                    structuredAnswer = structuredAnswer
                ).onSuccess {
                    succeeded = true
                    val topic = moment.tags.firstOrNull()?.takeIf { it.isNotBlank() } ?: moment.momentTypeEnum.labelEn
                    container.profileRepository.recordInterestSignal(topic, InterestSignalType.CONTRIBUTE)
                    _feedback.value = "Contribution added"
                    onAdded()
                }.onFailure {
                    _feedback.value = it.localizedMessage ?: "Permission denied or unable to contribute."
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                _feedback.value = e.localizedMessage ?: "Could not add contribution."
            } finally {
                _uploadProgress.value = null
                onFinished(succeeded)
            }
        }
    }

    fun updateMoment(
        title: String,
        description: String,
        purpose: String,
        visibility: MomentVisibility,
        participation: ParticipationPermission,
        tags: List<String>
    ) {
        val moment = (momentState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            container.momentRepository.updateMoment(
                moment = moment,
                title = title,
                description = description,
                purpose = purpose,
                visibility = visibility,
                participation = participation,
                tags = tags
            ).onSuccess {
                _feedback.value = "Moment updated"
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Could not update Moment."
            }
        }
    }

    fun editContribution(
        contribution: Contribution,
        body: String,
        linkUrl: String,
        structuredAnswer: String
    ) {
        val moment = (momentState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            container.momentRepository.updateContribution(
                moment = moment,
                contribution = contribution,
                body = body,
                linkUrl = linkUrl,
                structuredAnswer = structuredAnswer
            ).onSuccess {
                _feedback.value = "Contribution updated"
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Could not update contribution."
            }
        }
    }

    fun deleteContribution(contribution: Contribution) {
        val moment = (momentState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            container.momentRepository.deleteContribution(moment, contribution)
                .onSuccess { _feedback.value = "Contribution removed" }
                .onFailure { _feedback.value = it.localizedMessage ?: "Could not delete contribution." }
        }
    }

    fun deleteMoment(onDeleted: () -> Unit, onFinished: () -> Unit = {}) {
        val moment = (momentState.value as? UiState.Success)?.data ?: run {
            onFinished()
            return
        }
        viewModelScope.launch {
            try {
                container.momentRepository.deleteMoment(moment)
                    .onSuccess {
                        _feedback.value = if (moment.isRemix) "Ripple deleted" else "Moment deleted"
                        onDeleted()
                    }
                    .onFailure {
                        _feedback.value = it.localizedMessage ?: "Could not delete Moment."
                    }
            } finally {
                onFinished()
            }
        }
    }

    fun initiateClosing() {
        val moment = (momentState.value as? UiState.Success)?.data ?: return
        val distinctContributors = contributions.value.map { it.authorId to it.authorName }.distinctBy { it.first }
        viewModelScope.launch {
            container.momentRepository.initiateClosingWorkflow(moment, distinctContributors)
                .onSuccess { _feedback.value = "Closing initiated — consent requests sent." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to initiate closing." }
        }
    }

    fun respondToConsent(decision: ArchiveConsentState) {
        val myContributionIds = contributions.value.filter { it.authorId == currentUserId }.map { it.id }
        viewModelScope.launch {
            container.momentRepository.respondToArchiveConsent(momentId, myContributionIds, decision)
                .onSuccess {
                    _feedback.value = if (decision == ArchiveConsentState.APPROVED) {
                        "تم حفظ قرارك: موافق على الأرشفة / Approved for archive"
                    } else {
                        "تم حفظ قرارك: مستبعد من الأرشفة / Excluded from archive"
                    }
                }
                .onFailure {
                    _feedback.value = it.localizedMessage ?: "Could not save consent choice."
                }
        }
    }

    fun finalizeArchive() {
        val moment = (momentState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            container.momentRepository.finalizeArchive(moment)
                .onSuccess { _feedback.value = "Moment archived as read-only" }
                .onFailure { _feedback.value = it.localizedMessage ?: "Could not finalize archive." }
        }
    }

    fun generateArchiveSummary(isArabic: Boolean) {
        val moment = (momentState.value as? UiState.Success)?.data ?: return
        val approvedTexts = contributions.value
            .filter { it.consentEnum == ArchiveConsentState.APPROVED }
            .map { if (it.structuredAnswer.isNotBlank()) "${it.structuredPrompt}: ${it.structuredAnswer}" else it.body }
            .filter { it.isNotBlank() }

        viewModelScope.launch {
            _archiveSummaryState.value = UiState.Loading
            container.assistant.summarizeArchive(moment.title, approvedTexts, isArabic)
                .onSuccess { _archiveSummaryState.value = UiState.Success(it) }
                .onFailure { _archiveSummaryState.value = UiState.Error(it.localizedMessage ?: "Summary unavailable.") }
        }
    }

    companion object {
        fun factory(momentId: String, userId: String, container: MomentaContainer): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { MomentDetailViewModel(momentId, userId, container) }
            }
    }
}
