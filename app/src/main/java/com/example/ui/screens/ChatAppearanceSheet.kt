package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EditorialChip
import com.example.core.designsystem.EditorialSecondaryButton
import com.example.core.designsystem.MomentaColors
import com.example.core.preferences.ChatAppearanceSettings
import com.example.core.preferences.ChatBubbleShape
import com.example.core.preferences.ChatBubbleTheme
import com.example.core.preferences.ChatWallpaperPreset
import com.example.domain.model.ChatMessage

@Composable
fun ChatWallpaperBackdrop(
    preset: ChatWallpaperPreset,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = MomentaColors.current
    if (preset == ChatWallpaperPreset.NONE) {
        Box(modifier = modifier.background(palette.background))
        return
    }
    val gradientColors = when (preset) {
        ChatWallpaperPreset.PATTERN_DOODLE -> if (isDark) {
            listOf(Color(0xFF1A1D1B), Color(0xFF121514))
        } else {
            listOf(Color(0xFFEFEAE2), Color(0xFFE4DDD2))
        }
        ChatWallpaperPreset.EMERALD_SILK -> if (isDark) {
            listOf(Color(0xFF0E3427), Color(0xFF081B15))
        } else {
            listOf(Color(0xFFD9EFE3), Color(0xFFC2E3D2))
        }
        ChatWallpaperPreset.MIDNIGHT_AURORA -> if (isDark) {
            listOf(Color(0xFF13223F), Color(0xFF1C1430), Color(0xFF111218))
        } else {
            listOf(Color(0xFFDCE6F7), Color(0xFFE6DCF5))
        }
        ChatWallpaperPreset.WARM_SAND -> if (isDark) {
            listOf(Color(0xFF33271D), Color(0xFF1C1713))
        } else {
            listOf(Color(0xFFF3E8D8), Color(0xFFE6D5BE))
        }
        ChatWallpaperPreset.STARLIGHT -> if (isDark) {
            listOf(Color(0xFF111524), Color(0xFF090B12))
        } else {
            listOf(Color(0xFFE3E7F2), Color(0xFFD4DAEA))
        }
        ChatWallpaperPreset.NONE -> listOf(palette.background, palette.background)
    }
    val lineTint = if (isDark) Color.White.copy(alpha = 0.055f) else Color.Black.copy(alpha = 0.055f)
    val accentTint = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f)

    Box(
        modifier = modifier.background(Brush.verticalGradient(gradientColors))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            when (preset) {
                ChatWallpaperPreset.PATTERN_DOODLE -> {
                    val step = 64.dp.toPx()
                    val cols = (w / step).toInt() + 2
                    val rows = (h / step).toInt() + 2
                    for (r in 0..rows) {
                        for (c in 0..cols) {
                            val cx = c * step + if (r % 2 == 0) 0f else step * 0.5f
                            val cy = r * step
                            val idx = (r * 7 + c * 13) % 4
                            when (idx) {
                                0 -> drawCircle(lineTint, radius = 9.dp.toPx(), center = Offset(cx, cy), style = Stroke(1.3.dp.toPx()))
                                1 -> {
                                    val s = 7.dp.toPx()
                                    val diamond = Path().apply {
                                        moveTo(cx, cy - s)
                                        lineTo(cx + s, cy)
                                        lineTo(cx, cy + s)
                                        lineTo(cx - s, cy)
                                        close()
                                    }
                                    drawPath(diamond, lineTint, style = Stroke(1.2.dp.toPx()))
                                }
                                2 -> drawCircle(accentTint, radius = 2.6.dp.toPx(), center = Offset(cx, cy))
                                else -> drawLine(
                                    lineTint,
                                    start = Offset(cx - 8.dp.toPx(), cy + 5.dp.toPx()),
                                    end = Offset(cx + 8.dp.toPx(), cy - 5.dp.toPx()),
                                    strokeWidth = 1.2.dp.toPx()
                                )
                            }
                        }
                    }
                }
                ChatWallpaperPreset.EMERALD_SILK -> {
                    drawCircle(
                        color = accentTint,
                        radius = w * 0.72f,
                        center = Offset(w * 0.95f, h * 0.14f),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawCircle(
                        color = lineTint,
                        radius = w * 0.55f,
                        center = Offset(w * 0.1f, h * 0.85f),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
                ChatWallpaperPreset.MIDNIGHT_AURORA -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF6B5B95).copy(alpha = if (isDark) 0.24f else 0.16f), Color.Transparent),
                            center = Offset(w * 0.2f, h * 0.22f),
                            radius = w * 0.7f
                        ),
                        radius = w * 0.7f,
                        center = Offset(w * 0.2f, h * 0.22f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF3E7CB1).copy(alpha = if (isDark) 0.18f else 0.12f), Color.Transparent),
                            center = Offset(w * 0.85f, h * 0.75f),
                            radius = w * 0.65f
                        ),
                        radius = w * 0.65f,
                        center = Offset(w * 0.85f, h * 0.75f)
                    )
                }
                ChatWallpaperPreset.WARM_SAND -> {
                    val waveStep = 90.dp.toPx()
                    var y = waveStep
                    while (y < h + waveStep) {
                        val wave = Path().apply {
                            moveTo(0f, y)
                            cubicTo(w * 0.33f, y - 22.dp.toPx(), w * 0.66f, y + 22.dp.toPx(), w, y)
                        }
                        drawPath(wave, lineTint, style = Stroke(1.3.dp.toPx()))
                        y += waveStep
                    }
                }
                ChatWallpaperPreset.STARLIGHT -> {
                    var i = 0
                    while (i < 42) {
                        val sx = ((i * 197 + 43) % 1000) / 1000f * w
                        val sy = ((i * 313 + 71) % 1000) / 1000f * h
                        val rad = if (i % 5 == 0) 2.2.dp.toPx() else 1.2.dp.toPx()
                        val alpha = if (i % 5 == 0) 0.28f else 0.14f
                        drawCircle(
                            color = (if (isDark) Color(0xFFF6EFE2) else Color(0xFF424E70)).copy(alpha = alpha),
                            radius = rad,
                            center = Offset(sx, sy)
                        )
                        i++
                    }
                }
                ChatWallpaperPreset.NONE -> Unit
            }
        }
    }
}

@Composable
fun ChatReplyBanner(
    target: ChatMessage,
    accentColor: Color,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = MomentaColors.current
    val preview = when {
        target.body.isNotBlank() -> target.body.replace("\n", " ")
        target.isAudioMessage -> if (isArabic) "رسالة صوتية" else "Voice note"
        target.isImageMessage -> if (isArabic) "صورة" else "Photo"
        target.sharedMomentTitle.isNotBlank() -> target.sharedMomentTitle
        else -> ""
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.elevatedSurface,
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier
            .fillMaxWidth()
            .testTag("chat_reply_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accentColor)
            )
            Spacer(Modifier.width(10.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Reply,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = target.senderName.ifBlank { if (isArabic) "عضو" else "Member" },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("chat_reply_cancel_btn")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = if (isArabic) "إلغاء الرد" else "Cancel reply",
                    tint = palette.secondaryText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun ChatQuotedReplyBlock(
    senderName: String,
    previewText: String,
    accentColor: Color,
    textColor: Color,
    isMine: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (isMine) {
        Color.Black.copy(alpha = 0.16f)
    } else {
        Color.Black.copy(alpha = 0.08f)
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(28.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accentColor)
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = senderName.ifBlank { "Member" },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (previewText.isNotBlank()) {
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodySmall,
                        color = textColor.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatAppearanceBottomSheet(
    isArabic: Boolean,
    appearance: ChatAppearanceSettings,
    hasCustomWallpaper: Boolean,
    onDismiss: () -> Unit,
    onShapeChange: (ChatBubbleShape) -> Unit,
    onThemeChange: (ChatBubbleTheme) -> Unit,
    onPresetChange: (ChatWallpaperPreset) -> Unit,
    onPickCustomPhoto: () -> Unit,
    onRemoveCustomPhoto: () -> Unit
) {
    val palette = MomentaColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val theme = appearance.bubbleTheme
    val myBg = if (palette.isDark) theme.myBgDark else theme.myBgLight
    val myText = if (palette.isDark) theme.myTextDark else theme.myTextLight
    val peerBg = if (palette.isDark) theme.peerBgDark else theme.peerBgLight
    val accent = if (palette.isDark) theme.accentDark else theme.accentLight

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        modifier = Modifier.testTag("chat_appearance_sheet")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isArabic) "تخصيص الشات" else "Chat Appearance",
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.primaryText
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close", tint = palette.secondaryText)
                }
            }

            // Live mini preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, palette.border, RoundedCornerShape(18.dp))
            ) {
                ChatWallpaperBackdrop(
                    preset = appearance.wallpaperPreset,
                    isDark = palette.isDark,
                    modifier = Modifier.fillMaxSize()
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                ) {
                    Surface(
                        shape = appearance.bubbleShape.shapeFor(isMine = false, isRtl = isArabic),
                        color = peerBg,
                        modifier = Modifier.align(Alignment.Start).widthIn(max = 220.dp)
                    ) {
                        Text(
                            text = if (isArabic) "مساء النور، جاهز؟" else "Hey! Ready for tonight?",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.primaryText,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                    Surface(
                        shape = appearance.bubbleShape.shapeFor(isMine = true, isRtl = isArabic),
                        color = myBg,
                        modifier = Modifier.align(Alignment.End).widthIn(max = 240.dp)
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            ChatQuotedReplyBlock(
                                senderName = if (isArabic) "كريم" else "Karim",
                                previewText = if (isArabic) "مساء النور، جاهز؟" else "Hey! Ready for tonight?",
                                accentColor = accent,
                                textColor = myText,
                                isMine = true,
                                onClick = {}
                            )
                            Text(
                                text = if (isArabic) "أكيد، في الطريق دلوقتي!" else "On my way right now!",
                                style = MaterialTheme.typography.bodySmall,
                                color = myText,
                                modifier = Modifier.padding(horizontal = 2.dp)
                            )
                        }
                    }
                }
            }

            // Bubble shape selector
            Text(
                text = if (isArabic) "شكل الفقاعات" else "Bubble Shape",
                style = MaterialTheme.typography.labelLarge,
                color = palette.neutralAccent
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            ) {
                ChatBubbleShape.entries.forEach { shape ->
                    EditorialChip(
                        label = if (isArabic) shape.labelAr else shape.labelEn,
                        selected = appearance.bubbleShape == shape,
                        accentColor = accent,
                        onClick = { onShapeChange(shape) },
                        modifier = Modifier.testTag("chat_shape_${shape.code.lowercase()}")
                    )
                }
            }

            // Bubble color theme swatches
            Text(
                text = if (isArabic) "ألوان الفقاعات" else "Bubble Colors",
                style = MaterialTheme.typography.labelLarge,
                color = palette.neutralAccent
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            ) {
                ChatBubbleTheme.entries.forEach { option ->
                    val selected = appearance.bubbleTheme == option
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onThemeChange(option) }
                            .padding(4.dp)
                            .testTag("chat_theme_${option.code.lowercase()}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(option.swatch)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) palette.primaryText else Color.Transparent,
                                    shape = CircleShape
                                )
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isArabic) option.labelAr else option.labelEn,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) palette.primaryText else palette.secondaryText
                        )
                    }
                }
            }

            // Built-in luxury wallpapers
            Text(
                text = if (isArabic) "الخلفيات" else "Wallpapers",
                style = MaterialTheme.typography.labelLarge,
                color = palette.neutralAccent
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            ) {
                ChatWallpaperPreset.entries.forEach { preset ->
                    val selected = !hasCustomWallpaper && appearance.wallpaperPreset == preset
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onPresetChange(preset) }
                            .padding(2.dp)
                            .testTag("chat_wallpaper_preset_${preset.code.lowercase()}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(width = 62.dp, height = 78.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.verticalGradient(listOf(preset.previewStart, preset.previewEnd)))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) accent else palette.border,
                                    shape = RoundedCornerShape(12.dp)
                                )
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isArabic) preset.labelAr else preset.labelEn,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) palette.primaryText else palette.secondaryText,
                            maxLines = 1
                        )
                    }
                }
            }

            // Custom photo picker buttons
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                EditorialSecondaryButton(
                    text = if (isArabic) "صورة من جهازك" else "Choose photo",
                    onClick = onPickCustomPhoto,
                    testTag = "chat_wallpaper_pick_photo_btn",
                    modifier = Modifier.weight(1f)
                )
                if (hasCustomWallpaper) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.danger.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onRemoveCustomPhoto)
                            .testTag("chat_wallpaper_remove_photo_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                tint = palette.danger,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isArabic) "حذف" else "Clear",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.danger
                            )
                        }
                    }
                }
            }
        }
    }
}
