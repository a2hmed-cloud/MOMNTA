package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.MomentaColors
import com.example.core.media.AudioPlaybackState
import com.example.core.media.RecordedAudioDraft
import com.example.core.media.VoiceRecorderState

/**
 * Isolated WhatsApp-inspired Warm Editorial pill composer.
 *
 * Holds its own `draft` text state so typing or deleting characters never recomposes
 * the surrounding conversation header or message `LazyColumn`.
 */
@Composable
internal fun ChatComposerBar(
    conversationId: String?,
    isArabic: Boolean,
    pendingImageUri: String?,
    pendingAudioDraft: RecordedAudioDraft?,
    recorderState: VoiceRecorderState,
    recordingElapsedMs: Long,
    playbackState: AudioPlaybackState,
    onAttachMomentClick: (String) -> Unit,
    onAttachImageClick: () -> Unit,
    onStartRecordingClick: () -> Unit,
    onCancelRecordingClick: () -> Unit,
    onStopRecordingClick: () -> Unit,
    onTogglePreviewAudio: (String, String) -> Unit,
    onClearAttachment: () -> Unit,
    onSendText: (String) -> Unit,
    onSendImage: (String, String) -> Unit,
    onSendVoice: (String, Long, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = MomentaColors.current
    var draft by remember(conversationId) { mutableStateOf("") }
    val isRecording = recorderState is VoiceRecorderState.Recording
    val isRecorderBusy = recorderState is VoiceRecorderState.Starting || recorderState is VoiceRecorderState.Stopping
    val hasAttachment = pendingImageUri != null || pendingAudioDraft != null
    val hasSendableContent = draft.trim().isNotEmpty() || hasAttachment

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.background)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (hasAttachment && !isRecording) {
            ComposerAttachmentPreviewBar(
                isArabic = isArabic,
                pendingImageUri = pendingImageUri,
                pendingAudioDraft = pendingAudioDraft,
                playbackState = playbackState,
                onTogglePreviewAudio = onTogglePreviewAudio,
                onClearAttachment = onClearAttachment
            )
        }

        if (isRecording) {
            VoiceRecordingBar(
                isArabic = isArabic,
                elapsedMs = recordingElapsedMs,
                onCancel = onCancelRecordingClick,
                onStop = onStopRecordingClick
            )
        } else {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = palette.elevatedSurface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 2.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
                    ) {
                        IconButton(
                            onClick = onAttachImageClick,
                            modifier = Modifier.testTag("attach_image_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Image,
                                contentDescription = stringResource(R.string.chat_attach_image),
                                tint = palette.neutralAccent,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(
                            onClick = { onAttachMomentClick(draft) },
                            modifier = Modifier.testTag("attach_moment_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AttachFile,
                                contentDescription = if (isArabic) "مشاركة لحظة" else "Share Moment",
                                tint = palette.neutralAccent,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp, vertical = 12.dp)
                        ) {
                            if (draft.isEmpty()) {
                                Text(
                                    text = if (pendingAudioDraft != null) {
                                        if (isArabic) "أضف تعليقاً أو أرسل…" else "Add caption or send…"
                                    } else {
                                        if (isArabic) "رسالة…" else "Message…"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.secondaryText
                                )
                            }
                            BasicTextField(
                                value = draft,
                                onValueChange = { draft = it.take(2000) },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.primaryText),
                                cursorBrush = SolidColor(palette.mutedPurple),
                                maxLines = 5,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("message_input")
                            )
                        }
                    }
                }

                // Compact WhatsApp-style circular action button: Mic when empty, Send when content exists
                AnimatedContent(
                    targetState = hasSendableContent,
                    transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.85f)) togetherWith (fadeOut() + scaleOut(targetScale = 0.85f)) },
                    label = "chat_primary_action"
                ) { canSend ->
                    if (canSend) {
                        Surface(
                            shape = CircleShape,
                            color = palette.mutedPurple,
                            modifier = Modifier.size(48.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    val caption = draft.trim()
                                    val img = pendingImageUri
                                    val aud = pendingAudioDraft
                                    when {
                                        img != null -> {
                                            onSendImage(img, caption)
                                            draft = ""
                                        }
                                        aud != null -> {
                                            onSendVoice(aud.file.absolutePath, aud.durationMs, caption)
                                            draft = ""
                                        }
                                        caption.isNotEmpty() -> {
                                            onSendText(caption)
                                            draft = ""
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("send_message_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = if (isArabic) "إرسال" else "Send",
                                    tint = palette.background,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = palette.elevatedSurface,
                            border = BorderStroke(1.dp, palette.mutedPurple.copy(alpha = 0.45f)),
                            modifier = Modifier.size(48.dp)
                        ) {
                            IconButton(
                                enabled = !isRecorderBusy,
                                onClick = onStartRecordingClick,
                                modifier = Modifier.testTag("record_voice_btn")
                            ) {
                                if (isRecorderBusy) {
                                    CircularProgressIndicator(
                                        color = palette.mutedPurple,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = stringResource(R.string.chat_record_voice),
                                        tint = palette.mutedPurple,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
