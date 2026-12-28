package com.example.core.designsystem

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Intentional form-factor classification for MOMENTA's adaptive experience.
 * Mobile (COMPACT) keeps focused vertical scrolling; tablets (MEDIUM / EXPANDED)
 * unlock multi-column Pulse grids, two-pane Moment detail views, and split chat.
 */
enum class MomentaWindowClass {
    COMPACT,
    MEDIUM,
    EXPANDED;

    val isTablet: Boolean get() = this != COMPACT
    val isExpanded: Boolean get() = this == EXPANDED

    companion object {
        fun fromWidth(width: Dp): MomentaWindowClass = when {
            width >= 840.dp -> EXPANDED
            width >= 600.dp -> MEDIUM
            else -> COMPACT
        }
    }
}

val LocalMomentaWindowClass = compositionLocalOf { MomentaWindowClass.COMPACT }
