package com.example.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.People
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.repository.FS_MEDIA_SCHEME
import com.example.domain.model.Moment
import com.example.domain.model.MomentLifecycle
import com.example.domain.model.MomentType
import com.example.domain.model.MomentVisibility

@Composable
fun MomentaBrandMark(
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val palette = MomentaColors.current
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.ic_momenta_symbol)
    } else null
    SubcomposeAsyncImage(
        model = R.drawable.ic_momenta_symbol,
        contentDescription = "MOMENTA interconnected circular symbol",
        contentScale = ContentScale.Crop,
        error = {
            if (previewPainter != null) {
                Image(painter = previewPainter, contentDescription = null, contentScale = ContentScale.Crop)
            }
        },
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(1.dp, palette.border, CircleShape)
    )
}

val LocalFirestoreMediaLoader =
    androidx.compose.runtime.compositionLocalOf<com.example.data.repository.MediaStorageRepository?> { null }

private sealed interface MediaLoadState {
    data object Loading : MediaLoadState
    data class Loaded(val bitmap: android.graphics.Bitmap) : MediaLoadState
    data object Error : MediaLoadState
}

@Composable
fun EditorialCoverImage(
    coverKey: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    aspectRatio: Float = 16f / 9f,
    contentScale: ContentScale = ContentScale.Fit,
    backdropColor: Color? = null,
    onClick: (() -> Unit)? = null
) {
    val palette = MomentaColors.current
    val resolvedBackdrop = backdropColor ?: palette.mediaBackdrop
    var retryKey by remember(coverKey) { mutableIntStateOf(0) }

    val fallbackRes = when (coverKey) {
        "gathering" -> R.drawable.img_moment_gathering
        "journal" -> R.drawable.img_moment_journal
        "hero" -> R.drawable.img_welcome_hero
        else -> R.drawable.img_moment_studio
    }

    val containerMod = modifier
        .fillMaxWidth()
        .aspectRatio(aspectRatio)
        .background(resolvedBackdrop)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }

    if (coverKey.startsWith(FS_MEDIA_SCHEME)) {
        val loader = LocalFirestoreMediaLoader.current
        val loadState by produceState<MediaLoadState>(
            initialValue = MediaLoadState.Loading,
            key1 = coverKey,
            key2 = loader,
            key3 = retryKey
        ) {
            value = MediaLoadState.Loading
            val bmp = loader?.loadMediaBitmap(coverKey)
            value = if (bmp != null && !bmp.isRecycled) {
                MediaLoadState.Loaded(bmp)
            } else {
                MediaLoadState.Error
            }
        }
        Box(contentAlignment = Alignment.Center, modifier = containerMod) {
            when (val s = loadState) {
                MediaLoadState.Loading -> CircularProgressIndicator(
                    color = palette.neutralAccent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(24.dp)
                )
                is MediaLoadState.Loaded -> Image(
                    bitmap = s.bitmap.asImageBitmap(),
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize()
                )
                MediaLoadState.Error -> MediaErrorPlaceholder(
                    onRetry = { retryKey++ }
                )
            }
        }
        return
    }

    val model: Any = when {
        coverKey == "studio" -> R.drawable.img_moment_studio
        coverKey == "gathering" -> R.drawable.img_moment_gathering
        coverKey == "journal" -> R.drawable.img_moment_journal
        coverKey == "hero" -> R.drawable.img_welcome_hero
        coverKey.startsWith("content://") || coverKey.startsWith("file://") || coverKey.startsWith("http") -> coverKey
        else -> R.drawable.img_moment_studio
    }

    if (LocalInspectionMode.current) {
        Box(contentAlignment = Alignment.Center, modifier = containerMod) {
            Image(
                painter = painterResource(fallbackRes),
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    val context = LocalContext.current
    val request = remember(context, model, retryKey) {
        ImageRequest.Builder(context)
            .data(model)
            .crossfade(true)
            .setParameter("retry_key", retryKey)
            .build()
    }

    Box(contentAlignment = Alignment.Center, modifier = containerMod) {
        SubcomposeAsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = contentScale,
            loading = {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    CircularProgressIndicator(
                        color = palette.neutralAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(24.dp)
                    )
                }
            },
            error = {
                MediaErrorPlaceholder(onRetry = { retryKey++ })
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
internal fun MediaErrorPlaceholder(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = MomentaColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxSize()
            .clickable(onClick = onRetry)
            .padding(16.dp)
            .testTag("media_retry_btn")
    ) {
        Icon(
            imageVector = Icons.Outlined.BrokenImage,
            contentDescription = null,
            tint = palette.secondaryText,
            modifier = Modifier.size(26.dp)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.media_load_error),
            style = MaterialTheme.typography.labelSmall,
            color = palette.secondaryText
        )
        Spacer(Modifier.height(4.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Refresh,
                contentDescription = null,
                tint = palette.mutedPurple,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = stringResource(R.string.media_retry),
                style = MaterialTheme.typography.labelSmall,
                color = palette.mutedPurple
            )
        }
    }
}

fun momentTypeIcon(type: MomentType): ImageVector = when (type) {
    MomentType.EXPRESSION -> Icons.Outlined.AutoAwesome
    MomentType.QUESTION -> Icons.Outlined.QuestionAnswer
    MomentType.CREATION -> Icons.Outlined.Lightbulb
    MomentType.DISCOVERY -> Icons.Outlined.Explore
    MomentType.CHALLENGE -> Icons.Rounded.Grain
    MomentType.GATHERING -> Icons.Outlined.Group
}

fun visibilityIcon(visibility: MomentVisibility): ImageVector = when (visibility) {
    MomentVisibility.PUBLIC -> Icons.Outlined.Public
    MomentVisibility.CONNECTIONS -> Icons.Rounded.People
    MomentVisibility.INVITE_ONLY -> Icons.Outlined.Lock
    MomentVisibility.PRIVATE -> Icons.Outlined.Lock
}

@Composable
fun EditorialChip(
    label: String,
    selected: Boolean = false,
    icon: ImageVector? = null,
    accentColor: Color? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = MomentaColors.current
    val resolvedAccent = accentColor ?: palette.mutedPurple
    val bg = if (selected) resolvedAccent.copy(alpha = if (palette.isDark) 0.18f else 0.14f) else palette.elevatedSurface
    val borderColor = if (selected) resolvedAccent else palette.border
    val contentColor = if (selected) palette.primaryText else palette.secondaryText

    val interactiveMod = if (onClick != null) {
        modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    } else modifier

    Surface(
        shape = RoundedCornerShape(100.dp),
        color = bg,
        border = BorderStroke(1.dp, borderColor),
        modifier = interactiveMod
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) resolvedAccent else palette.secondaryText,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LifecyclePill(
    lifecycle: MomentLifecycle,
    isArabic: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = MomentaColors.current
    val (dotColor, bg) = when (lifecycle) {
        MomentLifecycle.CREATED -> palette.neutralAccent to palette.elevatedSurface
        MomentLifecycle.ACTIVE -> palette.success to palette.success.copy(alpha = 0.14f)
        MomentLifecycle.EVOLVING -> palette.mutedPurple to palette.mutedPurple.copy(alpha = 0.16f)
        MomentLifecycle.CLOSING -> palette.warning to palette.warning.copy(alpha = 0.15f)
        MomentLifecycle.ARCHIVED -> palette.secondaryText to palette.elevatedSurface
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg,
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.4f)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = lifecycle.label(isArabic),
                style = MaterialTheme.typography.labelSmall,
                color = palette.primaryText
            )
        }
    }
}

@Composable
fun MomentCard(
    moment: Moment,
    isArabic: Boolean,
    explanation: String? = null,
    isResonated: Boolean = false,
    isSaved: Boolean = false,
    onOpen: () -> Unit,
    onResonate: () -> Unit,
    onRemix: () -> Unit,
    onSave: () -> Unit,
    onImageClick: (() -> Unit)? = null,
    onOpenAuthorProfile: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = MomentaColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
            .testTag("moment_card_${moment.id}")
    ) {
        Column {
            if (moment.coverKey.isNotBlank()) {
                Box {
                    EditorialCoverImage(
                        coverKey = moment.coverKey,
                        contentDescription = moment.title,
                        aspectRatio = 16f / 9f,
                        onClick = onImageClick
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, palette.surface.copy(alpha = 0.88f))
                                )
                            )
                    )
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        EditorialChip(
                            label = moment.momentTypeEnum.label(isArabic),
                            selected = true,
                            icon = momentTypeIcon(moment.momentTypeEnum),
                            accentColor = palette.neutralAccent
                        )
                        LifecyclePill(lifecycle = moment.lifecycleEnum, isArabic = isArabic)
                    }
                }
            }

            Column(modifier = Modifier.padding(18.dp)) {
                if (moment.coverKey.isBlank()) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        EditorialChip(
                            label = moment.momentTypeEnum.label(isArabic),
                            selected = true,
                            icon = momentTypeIcon(moment.momentTypeEnum),
                            accentColor = palette.neutralAccent
                        )
                        LifecyclePill(lifecycle = moment.lifecycleEnum, isArabic = isArabic)
                    }
                    Spacer(Modifier.height(12.dp))
                }

                if (moment.isRemix && moment.originTitle.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Hub,
                            contentDescription = null,
                            tint = palette.mutedPurple,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isArabic) "أثر متتابع من: ${moment.originTitle}" else "Ripple from: ${moment.originTitle}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.mutedPurple,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Text(
                    text = moment.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.primaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = moment.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryText,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(14.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .let { mod ->
                            if (onOpenAuthorProfile != null && moment.ownerId.isNotBlank()) {
                                mod
                                    .minimumInteractiveComponentSize()
                                    .clickable { onOpenAuthorProfile(moment.ownerId) }
                                    .testTag("moment_author_${moment.id}")
                            } else mod
                        }
                        .padding(vertical = 2.dp, horizontal = 2.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(palette.mutedPurpleDeep.copy(alpha = if (palette.isDark) 0.45f else 0.16f))
                            .border(1.dp, palette.border, CircleShape)
                    ) {
                        Text(
                            text = moment.ownerDisplayName.take(1).uppercase().ifBlank { "M" },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primaryText
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = moment.ownerDisplayName.ifBlank { "Member" },
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (moment.ownerPseudonym.isNotBlank()) {
                            Text(
                                text = "@${moment.ownerPseudonym}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryText
                            )
                        }
                    }
                    Icon(
                        imageVector = visibilityIcon(moment.visibilityEnum),
                        contentDescription = moment.visibilityEnum.label(isArabic),
                        tint = palette.secondaryText,
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (!explanation.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        color = palette.elevatedSurface,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = explanation,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.neutralAccent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = palette.border)
                Spacer(Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MomentActionButton(
                        icon = if (isResonated) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        label = if (isResonated) stringResource(R.string.action_resonate) else stringResource(R.string.action_resonate_verb),
                        active = isResonated,
                        activeTint = palette.mutedPurple,
                        onClick = onResonate,
                        testTag = "resonate_btn_${moment.id}"
                    )
                    MomentActionButton(
                        icon = Icons.Outlined.ChatBubbleOutline,
                        label = stringResource(R.string.action_contribute),
                        active = false,
                        activeTint = palette.primaryText,
                        onClick = onOpen,
                        testTag = "enter_btn_${moment.id}"
                    )
                    MomentActionButton(
                        icon = Icons.Rounded.Hub,
                        label = stringResource(R.string.action_remix),
                        active = false,
                        activeTint = palette.mutedPurple,
                        onClick = onRemix,
                        testTag = "ripple_btn_${moment.id}"
                    )
                    MomentActionButton(
                        icon = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                        label = if (isSaved) stringResource(R.string.action_saved) else stringResource(R.string.action_save),
                        active = isSaved,
                        activeTint = palette.neutralAccent,
                        onClick = onSave,
                        testTag = "save_btn_${moment.id}"
                    )
                }
            }
        }
    }
}

@Composable
private fun MomentActionButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeTint: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = MomentaColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) activeTint else palette.secondaryText,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) activeTint else palette.secondaryText,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
fun EditorialPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    testTag: String = ""
) {
    val palette = MomentaColors.current
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.primaryText,
            contentColor = palette.onPrimaryButton,
            disabledContainerColor = palette.elevatedSurface,
            disabledContentColor = palette.secondaryText
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .let { if (testTag.isNotBlank()) it.testTag(testTag) else it }
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = palette.onPrimaryButton,
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp)
            )
        } else {
            Text(text = text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun EditorialSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String = ""
) {
    val palette = MomentaColors.current
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, palette.border),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.primaryText),
        modifier = modifier
            .height(48.dp)
            .let { if (testTag.isNotBlank()) it.testTag(testTag) else it }
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun EditorialEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = MomentaColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(palette.elevatedSurface)
                .border(1.dp, palette.border, CircleShape)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.neutralAccent,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = palette.primaryText
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.secondaryText
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(22.dp))
            EditorialSecondaryButton(text = actionLabel, onClick = onAction)
        }
    }
}

@Composable
fun EditorialErrorBanner(
    message: String,
    retryLabel: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = MomentaColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.danger.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(14.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = palette.primaryText,
                modifier = Modifier.weight(1f)
            )
            if (onRetry != null) {
                Spacer(Modifier.width(12.dp))
                Text(
                    text = retryLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.primaryText,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun TabletMomentCard(
    moment: Moment,
    isArabic: Boolean,
    explanation: String? = null,
    isResonated: Boolean = false,
    isSaved: Boolean = false,
    onOpen: () -> Unit,
    onResonate: () -> Unit,
    onRemix: () -> Unit,
    onSave: () -> Unit,
    onImageClick: (() -> Unit)? = null,
    onOpenAuthorProfile: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = MomentaColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
            .testTag("tablet_moment_card_${moment.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .let { mod ->
                            if (onOpenAuthorProfile != null && moment.ownerId.isNotBlank()) {
                                mod
                                    .minimumInteractiveComponentSize()
                                    .clickable { onOpenAuthorProfile(moment.ownerId) }
                                    .testTag("tablet_moment_author_${moment.id}")
                            } else mod
                        }
                        .padding(vertical = 2.dp, horizontal = 2.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(palette.mutedPurpleDeep.copy(alpha = if (palette.isDark) 0.45f else 0.16f))
                            .border(1.dp, palette.border, CircleShape)
                    ) {
                        Text(
                            text = moment.ownerDisplayName.take(1).uppercase().ifBlank { "M" },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primaryText
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = moment.ownerDisplayName.ifBlank { "Member" },
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = moment.momentTypeEnum.label(isArabic),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.neutralAccent,
                            maxLines = 1
                        )
                    }
                }
                LifecyclePill(lifecycle = moment.lifecycleEnum, isArabic = isArabic)
            }

            if (moment.coverKey.isNotBlank()) {
                EditorialCoverImage(
                    coverKey = moment.coverKey,
                    contentDescription = moment.title,
                    aspectRatio = 16f / 9f,
                    onClick = onImageClick,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp))
                )
            }

            if (moment.isRemix && moment.originTitle.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Hub, contentDescription = null, tint = palette.mutedPurple, modifier = Modifier.size(13.dp))
                    Text(
                        text = if (isArabic) "تفرّع من: ${moment.originTitle}" else "Ripple: ${moment.originTitle}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedPurple,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = moment.title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.primaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = moment.description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.secondaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (!explanation.isNullOrBlank()) {
                Text(
                    text = explanation,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.neutralAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(color = palette.border)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                MomentActionButton(
                    icon = if (isResonated) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    label = if (isResonated) stringResource(R.string.action_resonate) else stringResource(R.string.action_resonate_verb),
                    active = isResonated,
                    activeTint = palette.mutedPurple,
                    onClick = onResonate,
                    testTag = "tablet_resonate_${moment.id}"
                )
                MomentActionButton(
                    icon = Icons.Rounded.Hub,
                    label = stringResource(R.string.action_remix),
                    active = false,
                    activeTint = palette.mutedPurple,
                    onClick = onRemix,
                    testTag = "tablet_ripple_${moment.id}"
                )
                MomentActionButton(
                    icon = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    label = if (isSaved) stringResource(R.string.action_saved) else stringResource(R.string.action_save),
                    active = isSaved,
                    activeTint = palette.neutralAccent,
                    onClick = onSave,
                    testTag = "tablet_save_${moment.id}"
                )
            }
        }
    }
}

@Composable
fun ShowMoreArrowButton(
    label: String,
    onClick: () -> Unit,
    loadUpward: Boolean = false,
    testTag: String = "show_more_btn",
    modifier: Modifier = Modifier
) {
    val palette = MomentaColors.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(100.dp),
            color = palette.elevatedSurface,
            border = BorderStroke(1.dp, palette.border),
            onClick = onClick,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag(testTag)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = if (loadUpward) {
                        Icons.Outlined.KeyboardArrowUp
                    } else {
                        Icons.Outlined.KeyboardArrowDown
                    },
                    contentDescription = null,
                    tint = palette.mutedPurple,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.primaryText
                )
            }
        }
    }
}
