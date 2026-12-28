package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.core.designsystem.MomentaColors
import com.example.core.media.AudioPlaybackState
import com.example.core.media.RecordedAudioDraft
import com.example.domain.model.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal fun formatAudioDuration(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSeconds / 60L
    val secs = totalSeconds % 60L
    return "%d:%02d".format(mins, secs)
}

@Composable
internal fun ChatImageBubble(
    message: ChatMessage,
    isArabic: Boolean,
    isSending: Boolean,
    onLoadImageBitmap: suspend (ChatMessage) -> Bitmap?,
    onOpenFullscreen: (Bitmap?) -> Unit
) {
    val palette = MomentaColors.current
    var retryKey by remember(message.id) { mutableIntStateOf(0) }
    val ratio = remember(message.mediaWidth, message.mediaHeight) {
        if (message.mediaWidth > 0 && message.mediaHeight > 0) {
            (message.mediaWidth.toFloat() / message.mediaHeight.toFloat()).coerceIn(0.65f, 1.8f)
        } else {
            1.25f
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(ratio)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.elevatedSurface)
            .testTag("chat_image_bubble_${message.clientMessageId.ifBlank { message.id }}")
    ) {
        when {
            message.localMediaUri.isNotBlank() -> {
                val parsed = remember(message.localMediaUri) { runCatching { Uri.parse(message.localMediaUri) }.getOrNull() }
                if (parsed != null) {
                    val context = LocalContext.current
                    val localBmp by produceState<Bitmap?>(initialValue = null, key1 = message.localMediaUri) {
                        value = withContext(Dispatchers.IO) {
                            runCatching {
                                context.contentResolver.openInputStream(parsed)?.use { input ->
                                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                                    BitmapFactory.decodeStream(input, null, opts)
                                }
                            }.getOrNull()
                        }
                    }
                    SubcomposeAsyncImage(
                        model = parsed,
                        contentDescription = if (isArabic) "صورة مرفقة" else "Attached image",
                        contentScale = ContentScale.Crop,
                        loading = { CircularProgressIndicator(color = palette.neutralAccent, strokeWidth = 2.dp) },
                        modifier = Modifier
                            .matchParentSize()
                            .clickable { onOpenFullscreen(localBmp) }
                    )
                }
            }
            message.mediaId.isNotBlank() -> {
                val loadedBitmap by produceState<Pair<Boolean, Bitmap?>>(
                    initialValue = false to null,
                    key1 = message.mediaId,
                    key2 = message.mediaContentKeyB64,
                    key3 = retryKey
                ) {
                    value = false to null
                    val bmp = onLoadImageBitmap(message)
                    value = true to bmp
                }
                val (done, bitmap) = loadedBitmap
                when {
                    !done -> CircularProgressIndicator(color = palette.neutralAccent, strokeWidth = 2.dp)
                    bitmap != null && !bitmap.isRecycled -> {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = if (isArabic) "صورة مشفرة" else "Encrypted image",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .matchParentSize()
                                .clickable { onOpenFullscreen(bitmap) }
                        )
                    }
                    else -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clickable { retryKey++ }
                                .padding(12.dp)
                        ) {
                            Icon(Icons.Outlined.BrokenImage, contentDescription = null, tint = palette.secondaryText)
                            Text(
                                text = if (isArabic) "تعذّر تحميل الصورة · أعد المحاولة" else "Could not load image · Tap to retry",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryText
                            )
                        }
                    }
                }
            }
        }

        if (isSending) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .matchParentSize()
                    .background(palette.background.copy(alpha = 0.45f))
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    CircularProgressIndicator(
                        color = palette.primaryText,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp)
                    )
                    if (message.uploadProgress > 0f) {
                        LinearProgressIndicator(
                            progress = { message.uploadProgress.coerceIn(0f, 1f) },
                            color = palette.mutedPurple,
                            trackColor = palette.border,
                            modifier = Modifier
                                .fillMaxWidth(0.65f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                        )
                    }
                }
            }
        } else if (message.encrypted && message.mediaId.isNotBlank()) {
            Surface(
                shape = CircleShape,
                color = palette.background.copy(alpha = 0.65f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = if (isArabic) "مشفر" else "Encrypted",
                    tint = palette.success,
                    modifier = Modifier
                        .padding(4.dp)
                        .size(12.dp)
                )
            }
        }
    }
}

@Composable
internal fun ChatAudioBubble(
    message: ChatMessage,
    isArabic: Boolean,
    isSending: Boolean,
    playbackState: AudioPlaybackState,
    onLoadAudioFile: suspend (ChatMessage, File) -> File?,
    onTogglePlay: (String, String) -> Unit
) {
    val palette = MomentaColors.current
    val context = LocalContext.current
    val playKey = message.clientMessageId.ifBlank { message.id }
    val isThisActive = playbackState.activeKey == playKey
    val isPlaying = isThisActive && playbackState.isPlaying
    val totalMs = if (isThisActive && playbackState.durationMs > 0) playbackState.durationMs.toLong() else message.mediaDurationMs
    val progress = if (isThisActive && playbackState.durationMs > 0) {
        (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    var retryKey by remember(playKey) { mutableIntStateOf(0) }
    val audioFileState by produceState<Pair<Boolean, File?>>(
        initialValue = false to null,
        key1 = message.localMediaUri,
        key2 = message.mediaId,
        key3 = retryKey
    ) {
        if (message.localMediaUri.isNotBlank()) {
            val f = File(message.localMediaUri)
            value = true to f.takeIf { it.exists() && it.length() > 0L }
        } else if (message.mediaId.isNotBlank()) {
            value = false to null
            value = true to onLoadAudioFile(message, context.cacheDir)
        } else {
            value = true to null
        }
    }

    val (loaded, file) = audioFileState
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .testTag("chat_audio_bubble_$playKey")
    ) {
        Surface(
            shape = CircleShape,
            color = palette.mutedPurple.copy(alpha = 0.22f),
            modifier = Modifier.size(48.dp)
        ) {
            IconButton(
                onClick = {
                    if (file != null) onTogglePlay(playKey, file.absolutePath) else retryKey++
                },
                modifier = Modifier.testTag("chat_audio_play_$playKey")
            ) {
                when {
                    isSending || !loaded -> CircularProgressIndicator(
                        color = palette.mutedPurple,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    file == null -> Icon(
                        imageVector = Icons.Outlined.BrokenImage,
                        contentDescription = if (isArabic) "إعادة تحميل الصوت" else "Retry audio load",
                        tint = palette.warning
                    )
                    else -> Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) {
                            if (isArabic) "إيقاف مؤقت" else "Pause"
                        } else {
                            if (isArabic) "تشغيل" else "Play"
                        },
                        tint = palette.primaryText
                    )
                }
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Outlined.GraphicEq, contentDescription = null, tint = palette.mutedPurple, modifier = Modifier.size(16.dp))
                Text(
                    text = if (isArabic) "رسالة صوتية" else "Voice note",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.primaryText
                )
            }
            LinearProgressIndicator(
                progress = { if (isSending) message.uploadProgress.coerceIn(0f, 1f) else progress },
                color = palette.mutedPurple,
                trackColor = palette.border,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
            )
            Text(
                text = if (isThisActive && playbackState.positionMs > 0) {
                    "${formatAudioDuration(playbackState.positionMs.toLong())} / ${formatAudioDuration(totalMs)}"
                } else {
                    formatAudioDuration(totalMs)
                },
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = palette.secondaryText
            )
        }
    }
}

@Composable
internal fun ComposerAttachmentPreviewBar(
    isArabic: Boolean,
    pendingImageUri: String?,
    pendingAudioDraft: RecordedAudioDraft?,
    playbackState: AudioPlaybackState,
    onTogglePreviewAudio: (String, String) -> Unit,
    onClearAttachment: () -> Unit
) {
    val palette = MomentaColors.current
    Surface(
        color = palette.elevatedSurface,
        border = BorderStroke(1.dp, palette.border),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("composer_attachment_preview")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            if (!pendingImageUri.isNullOrBlank()) {
                val uri = remember(pendingImageUri) { runCatching { Uri.parse(pendingImageUri) }.getOrNull() }
                if (uri != null) {
                    SubcomposeAsyncImage(
                        model = uri,
                        contentDescription = if (isArabic) "معاينة الصورة" else "Image preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic) "صورة جاهزة للإرسال" else "Photo ready to send",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isArabic) "تُضغط وتُشفّر تلقائياً في المحادثات المشفرة" else "Auto-compressed & encrypted on E2EE chats",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else if (pendingAudioDraft != null) {
                val key = "draft_${pendingAudioDraft.file.name}"
                val isPlaying = playbackState.activeKey == key && playbackState.isPlaying
                IconButton(
                    onClick = { onTogglePreviewAudio(key, pendingAudioDraft.file.absolutePath) },
                    modifier = Modifier.testTag("composer_audio_preview_play_btn")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isArabic) "معاينة التسجيل" else "Preview recording",
                        tint = palette.mutedPurple
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic) "رسالة صوتية جاهزة" else "Voice note ready",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.primaryText
                    )
                    Text(
                        text = formatAudioDuration(pendingAudioDraft.durationMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = palette.secondaryText
                    )
                }
            }
            IconButton(
                onClick = onClearAttachment,
                modifier = Modifier.testTag("composer_clear_attachment_btn")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = if (isArabic) "إزالة المرفق" else "Remove attachment",
                    tint = palette.secondaryText
                )
            }
        }
    }
}

@Composable
internal fun VoiceRecordingBar(
    isArabic: Boolean,
    elapsedMs: Long,
    onCancel: () -> Unit,
    onStop: () -> Unit
) {
    val palette = MomentaColors.current
    Surface(
        color = palette.danger.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag("voice_recording_bar")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier.testTag("voice_cancel_btn")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = if (isArabic) "إلغاء التسجيل" else "Cancel recording",
                    tint = palette.danger
                )
            }
            Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = null,
                tint = palette.danger,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = if (isArabic) "جاري التسجيل…" else "Recording…",
                style = MaterialTheme.typography.labelLarge,
                color = palette.primaryText,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = formatAudioDuration(elapsedMs),
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                color = palette.danger
            )
            IconButton(
                onClick = onStop,
                modifier = Modifier.testTag("voice_stop_btn")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = if (isArabic) "إيقاف التسجيل" else "Stop recording",
                    tint = palette.primaryText
                )
            }
        }
    }
}
