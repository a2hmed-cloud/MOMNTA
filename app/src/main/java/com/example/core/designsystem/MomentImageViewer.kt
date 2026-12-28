package com.example.core.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.repository.FS_MEDIA_SCHEME

data class MomentImageViewerData(
    val imageKey: String,
    val title: String,
    val subtitle: String = "",
    val badge: String = "",
    val openMomentId: String? = null,
    val bitmapOverride: android.graphics.Bitmap? = null
)

private sealed interface ViewerLoadState {
    data object Loading : ViewerLoadState
    data class Loaded(val bitmap: android.graphics.Bitmap) : ViewerLoadState
    data object Error : ViewerLoadState
}

/**
 * Full-screen uncropped media viewer with pinch/pan zoom, double-tap reset,
 * loading/error/retry states, and readable editorial caption overlay.
 */
@Composable
fun MomentImageViewerDialog(
    data: MomentImageViewerData,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onOpenMoment: ((String) -> Unit)? = null
) {
    val palette = MomentaColors.current
    var scale by remember(data.imageKey) { mutableFloatStateOf(1f) }
    var offset by remember(data.imageKey) { mutableStateOf(Offset.Zero) }
    var showChrome by remember(data.imageKey) { mutableStateOf(true) }
    var retryKey by remember(data.imageKey) { mutableIntStateOf(0) }

    // Full-screen photo stage stays clean dark matte so photographs read without glare.
    val stageColor = Color(0xFF0A0A09)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(stageColor)
                .testTag("image_viewer_overlay")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(data.imageKey) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 4.5f)
                            scale = newScale
                            offset = if (newScale > 1f) {
                                val maxX = (size.width * (newScale - 1f)) / 2f
                                val maxY = (size.height * (newScale - 1f)) / 2f
                                Offset(
                                    x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                                )
                            } else {
                                Offset.Zero
                            }
                        }
                    }
                    .pointerInput(data.imageKey) {
                        detectTapGestures(
                            onTap = { showChrome = !showChrome },
                            onDoubleTap = {
                                if (scale > 1.2f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.4f
                                }
                            }
                        )
                    }
            ) {
                val imageMod = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )

                val overrideBmp = data.bitmapOverride
                if (overrideBmp != null && !overrideBmp.isRecycled) {
                    Image(
                        bitmap = overrideBmp.asImageBitmap(),
                        contentDescription = data.title,
                        contentScale = ContentScale.Fit,
                        modifier = imageMod
                    )
                } else if (data.imageKey.startsWith(FS_MEDIA_SCHEME)) {
                    val loader = LocalFirestoreMediaLoader.current
                    val loadState by produceState<ViewerLoadState>(
                        initialValue = ViewerLoadState.Loading,
                        key1 = data.imageKey,
                        key2 = loader,
                        key3 = retryKey
                    ) {
                        value = ViewerLoadState.Loading
                        val bmp = loader?.loadMediaBitmap(data.imageKey)
                        value = if (bmp != null && !bmp.isRecycled) {
                            ViewerLoadState.Loaded(bmp)
                        } else {
                            ViewerLoadState.Error
                        }
                    }
                    when (val s = loadState) {
                        ViewerLoadState.Loading -> CircularProgressIndicator(color = DarkNeutralAccent, strokeWidth = 2.dp)
                        is ViewerLoadState.Loaded -> Image(
                            bitmap = s.bitmap.asImageBitmap(),
                            contentDescription = data.title,
                            contentScale = ContentScale.Fit,
                            modifier = imageMod
                        )
                        ViewerLoadState.Error -> MediaErrorPlaceholder(onRetry = { retryKey++ })
                    }
                } else {
                    val fallbackRes = when (data.imageKey) {
                        "gathering" -> R.drawable.img_moment_gathering
                        "journal" -> R.drawable.img_moment_journal
                        "hero" -> R.drawable.img_welcome_hero
                        else -> R.drawable.img_moment_studio
                    }
                    val model: Any = when {
                        data.imageKey == "studio" -> R.drawable.img_moment_studio
                        data.imageKey == "gathering" -> R.drawable.img_moment_gathering
                        data.imageKey == "journal" -> R.drawable.img_moment_journal
                        data.imageKey == "hero" -> R.drawable.img_welcome_hero
                        data.imageKey.startsWith("content://") ||
                            data.imageKey.startsWith("file://") ||
                            data.imageKey.startsWith("http") -> data.imageKey
                        else -> R.drawable.img_moment_studio
                    }
                    if (LocalInspectionMode.current) {
                        Image(
                            painter = painterResource(fallbackRes),
                            contentDescription = data.title,
                            contentScale = ContentScale.Fit,
                            modifier = imageMod
                        )
                    } else {
                        val context = LocalContext.current
                        val request = remember(context, model, retryKey) {
                            ImageRequest.Builder(context)
                                .data(model)
                                .crossfade(true)
                                .setParameter("retry_key", retryKey)
                                .build()
                        }
                        SubcomposeAsyncImage(
                            model = request,
                            contentDescription = data.title,
                            contentScale = ContentScale.Fit,
                            loading = {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    CircularProgressIndicator(color = DarkNeutralAccent, strokeWidth = 2.dp)
                                }
                            },
                            error = { MediaErrorPlaceholder(onRetry = { retryKey++ }) },
                            modifier = imageMod
                        )
                    }
                }
            }

            if (showChrome) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f)
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("image_viewer_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = if (isArabic) "إغلاق" else "Close",
                                tint = DarkWarmIvory,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    if (scale > 1.05f) {
                        EditorialChip(
                            label = if (isArabic) "إعادة الضبط" else "Reset zoom",
                            selected = true,
                            accentColor = palette.neutralAccent,
                            onClick = {
                                scale = 1f
                                offset = Offset.Zero
                            }
                        )
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 20.dp)
                ) {
                    if (data.badge.isNotBlank()) {
                        EditorialChip(
                            label = data.badge,
                            selected = true,
                            accentColor = DarkMutedPurple
                        )
                    }
                    if (data.title.isNotBlank()) {
                        Text(
                            text = data.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = DarkWarmIvory,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (data.subtitle.isNotBlank()) {
                        Text(
                            text = data.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = DarkWarmSecondaryText,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val targetId = data.openMomentId
                    if (!targetId.isNullOrBlank() && onOpenMoment != null) {
                        Spacer(Modifier.height(4.dp))
                        EditorialChip(
                            label = if (isArabic) "فتح اللحظة" else "Open Moment",
                            selected = true,
                            icon = Icons.Outlined.OpenInFull,
                            accentColor = DarkNeutralAccent,
                            onClick = {
                                onDismiss()
                                onOpenMoment(targetId)
                            },
                            modifier = Modifier.testTag("image_viewer_open_moment_btn")
                        )
                    }
                }
            }
        }
    }
}
