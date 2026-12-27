package com.qalamnotes.app.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration

enum class WindowSizeClass {
    /** Phones (< 600dp width) */
    COMPACT,
    /** Small tablets & unfolded foldables (600..839dp width) */
    MEDIUM,
    /** Large tablets & desktop/DeX windows (>= 840dp width) */
    EXPANDED
}

@Composable
fun rememberWindowSizeClass(): WindowSizeClass {
    val widthDp = LocalConfiguration.current.screenWidthDp
    return when {
        widthDp >= 840 -> WindowSizeClass.EXPANDED
        widthDp >= 600 -> WindowSizeClass.MEDIUM
        else -> WindowSizeClass.COMPACT
    }
}
