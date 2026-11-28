package org.sparcs.soap.app.features.friends.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLayoutDirection

/**
 * A Scaffold's padding without its bottom, for a frame around content that scrolls under the
 * navigation bar. The bottom goes inside the scrolling content instead, so the last row can
 * scroll clear of the bar while everything above it shows through.
 */
@Composable
internal fun PaddingValues.exceptBottom(): PaddingValues {
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = calculateStartPadding(direction),
        top = calculateTopPadding(),
        end = calculateEndPadding(direction),
    )
}
