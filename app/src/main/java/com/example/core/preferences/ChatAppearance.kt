package com.example.core.preferences

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

enum class ChatBubbleShape(
    val code: String,
    val labelEn: String,
    val labelAr: String
) {
    CLASSIC("CLASSIC", "Classic", "كلاسيكي"),
    PILL("PILL", "Soft Pill", "ناعم دائري"),
    EDITORIAL("EDITORIAL", "Editorial", "معماري"),
    WAVE("WAVE", "Wave", "انسيابي");

    fun shapeFor(isMine: Boolean, isRtl: Boolean): Shape {
        val endSide = if (isRtl) !isMine else isMine
        return when (this) {
            CLASSIC -> if (endSide) {
                RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 5.dp)
            } else {
                RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 5.dp, bottomEnd = 18.dp)
            }
            PILL -> RoundedCornerShape(24.dp)
            EDITORIAL -> if (endSide) {
                RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 10.dp, bottomEnd = 2.dp)
            } else {
                RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 2.dp, bottomEnd = 10.dp)
            }
            WAVE -> if (endSide) {
                RoundedCornerShape(topStart = 22.dp, topEnd = 6.dp, bottomStart = 22.dp, bottomEnd = 18.dp)
            } else {
                RoundedCornerShape(topStart = 6.dp, topEnd = 22.dp, bottomStart = 18.dp, bottomEnd = 22.dp)
            }
        }
    }

    companion object {
        fun fromCode(raw: String?): ChatBubbleShape =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: CLASSIC
    }
}

enum class ChatBubbleTheme(
    val code: String,
    val labelEn: String,
    val labelAr: String,
    val swatch: Color,
    val myBgDark: Color,
    val myTextDark: Color,
    val peerBgDark: Color,
    val accentDark: Color,
    val myBgLight: Color,
    val myTextLight: Color,
    val peerBgLight: Color,
    val accentLight: Color
) {
    DEFAULT(
        code = "DEFAULT",
        labelEn = "Plum",
        labelAr = "مومنتا",
        swatch = Color(0xFF7D6CA8),
        myBgDark = Color(0xFF4F4469),
        myTextDark = Color(0xFFF5F1EB),
        peerBgDark = Color(0xFF262421),
        accentDark = Color(0xFFA796D1),
        myBgLight = Color(0xFFEDE8F7),
        myTextLight = Color(0xFF231E2E),
        peerBgLight = Color(0xFFFFFFFF),
        accentLight = Color(0xFF6B5B95)
    ),
    EMERALD(
        code = "EMERALD",
        labelEn = "Emerald",
        labelAr = "زمردي",
        swatch = Color(0xFF1A6B4A),
        myBgDark = Color(0xFF124732),
        myTextDark = Color(0xFFEDF7F1),
        peerBgDark = Color(0xFF1F2724),
        accentDark = Color(0xFF5DC495),
        myBgLight = Color(0xFFDDF5E4),
        myTextLight = Color(0xFF11291D),
        peerBgLight = Color(0xFFFFFFFF),
        accentLight = Color(0xFF16734B)
    ),
    SAPPHIRE(
        code = "SAPPHIRE",
        labelEn = "Sapphire",
        labelAr = "كحلي",
        swatch = Color(0xFF2C5FA8),
        myBgDark = Color(0xFF1A3A66),
        myTextDark = Color(0xFFEEF4FC),
        peerBgDark = Color(0xFF1F252F),
        accentDark = Color(0xFF78A9EE),
        myBgLight = Color(0xFFDCEBFF),
        myTextLight = Color(0xFF12233B),
        peerBgLight = Color(0xFFFFFFFF),
        accentLight = Color(0xFF2457A0)
    ),
    TERRACOTTA(
        code = "TERRACOTTA",
        labelEn = "Terracotta",
        labelAr = "دافئ",
        swatch = Color(0xFFA45C40),
        myBgDark = Color(0xFF593226),
        myTextDark = Color(0xFFFCF2EC),
        peerBgDark = Color(0xFF292320),
        accentDark = Color(0xFFE09778),
        myBgLight = Color(0xFFFBE5DA),
        myTextLight = Color(0xFF361D15),
        peerBgLight = Color(0xFFFFFFFF),
        accentLight = Color(0xFF9C5135)
    ),
    GRAPHITE(
        code = "GRAPHITE",
        labelEn = "Graphite",
        labelAr = "رمادي",
        swatch = Color(0xFF5A5650),
        myBgDark = Color(0xFF383531),
        myTextDark = Color(0xFFF3F0EA),
        peerBgDark = Color(0xFF242320),
        accentDark = Color(0xFFC4BDB2),
        myBgLight = Color(0xFFE8E4DC),
        myTextLight = Color(0xFF23211E),
        peerBgLight = Color(0xFFFFFFFF),
        accentLight = Color(0xFF5E5850)
    ),
    ROSE(
        code = "ROSE",
        labelEn = "Rose",
        labelAr = "وردي",
        swatch = Color(0xFF9C4E6F),
        myBgDark = Color(0xFF562B3E),
        myTextDark = Color(0xFFFDF0F5),
        peerBgDark = Color(0xFF282124),
        accentDark = Color(0xFFDF8FB0),
        myBgLight = Color(0xFFF9E1EC),
        myTextLight = Color(0xFF351724),
        peerBgLight = Color(0xFFFFFFFF),
        accentLight = Color(0xFF924163)
    );

    companion object {
        fun fromCode(raw: String?): ChatBubbleTheme =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: DEFAULT
    }
}

enum class ChatWallpaperPreset(
    val code: String,
    val labelEn: String,
    val labelAr: String,
    val previewStart: Color,
    val previewEnd: Color
) {
    NONE("NONE", "Default", "الافتراضي", Color(0xFF1F1E1C), Color(0xFF171717)),
    PATTERN_DOODLE("PATTERN_DOODLE", "Pattern", "نقش ناعم", Color(0xFF1E2220), Color(0xFF151817)),
    EMERALD_SILK("EMERALD_SILK", "Forest", "غابة", Color(0xFF11382B), Color(0xFF0A1D17)),
    MIDNIGHT_AURORA("MIDNIGHT_AURORA", "Aurora", "شفق ليلي", Color(0xFF162544), Color(0xFF1D1530)),
    WARM_SAND("WARM_SAND", "Warm Sand", "رمال دافئة", Color(0xFF3E3024), Color(0xFF1E1915)),
    STARLIGHT("STARLIGHT", "Starlight", "نجوم", Color(0xFF121626), Color(0xFF0B0D14));

    companion object {
        fun fromCode(raw: String?): ChatWallpaperPreset =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: NONE
    }
}

@Immutable
data class ChatAppearanceSettings(
    val bubbleShape: ChatBubbleShape = ChatBubbleShape.CLASSIC,
    val bubbleTheme: ChatBubbleTheme = ChatBubbleTheme.DEFAULT,
    val wallpaperPreset: ChatWallpaperPreset = ChatWallpaperPreset.NONE
)
