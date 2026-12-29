package com.example.core.preferences

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.example.R

enum class AppIconOption(
    val code: String,
    val aliasClassName: String,
    val labelEn: String,
    val labelAr: String,
    @DrawableRes val previewRes: Int,
    val accentHex: Long
) {
    OBSIDIAN(
        code = "OBSIDIAN",
        aliasClassName = "com.example.MainActivityObsidian",
        labelEn = "Obsidian",
        labelAr = "الأسود الكلاسيكي",
        previewRes = R.drawable.ic_icon_preview_obsidian,
        accentHex = 0xFF171717
    ),
    IVORY(
        code = "IVORY",
        aliasClassName = "com.example.MainActivityIvory",
        labelEn = "Warm Ivory",
        labelAr = "العاجي الدافئ",
        previewRes = R.drawable.ic_icon_preview_ivory,
        accentHex = 0xFFF4EFE6
    ),
    EMERALD(
        code = "EMERALD",
        aliasClassName = "com.example.MainActivityEmerald",
        labelEn = "Emerald",
        labelAr = "الزمردي الفاخر",
        previewRes = R.drawable.ic_icon_preview_emerald,
        accentHex = 0xFF0D382B
    ),
    PLUM(
        code = "PLUM",
        aliasClassName = "com.example.MainActivityPlum",
        labelEn = "Velvet Plum",
        labelAr = "البرقوقي المخملي",
        previewRes = R.drawable.ic_icon_preview_plum,
        accentHex = 0xFF2A1C3A
    ),
    SAPPHIRE(
        code = "SAPPHIRE",
        aliasClassName = "com.example.MainActivitySapphire",
        labelEn = "Sapphire",
        labelAr = "الكحلي الليلي",
        previewRes = R.drawable.ic_icon_preview_sapphire,
        accentHex = 0xFF0E1D36
    );

    companion object {
        fun fromCode(raw: String?): AppIconOption =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: OBSIDIAN
    }
}

object AppIconManager {
    fun getCurrentIcon(context: Context): AppIconOption {
        val pm = context.packageManager
        val pkg = context.packageName
        for (option in AppIconOption.entries) {
            val state = pm.getComponentEnabledSetting(ComponentName(pkg, option.aliasClassName))
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return option
            }
        }
        return AppIconOption.OBSIDIAN
    }

    /**
     * Switches the active launcher `<activity-alias>`.
     * Enables the target alias first so Android never sees zero launcher components.
     */
    fun applyIcon(context: Context, target: AppIconOption): Boolean = runCatching {
        val pm = context.packageManager
        val pkg = context.packageName
        pm.setComponentEnabledSetting(
            ComponentName(pkg, target.aliasClassName),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
        AppIconOption.entries
            .filter { it != target }
            .forEach { other ->
                pm.setComponentEnabledSetting(
                    ComponentName(pkg, other.aliasClassName),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        true
    }.getOrDefault(false)
}
