package com.minimo.launcher.ui.home.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import com.minimo.launcher.ui.components.ScreenTimeView

/** The line under the clock: today's screen time, placed like the clock above it. */
@Composable
fun HomeInfoLine(
    horizontalAlignment: Alignment.Horizontal,
    screenTimeMinutes: Long,
    onScreenTimeClick: () -> Unit,
    textColor: Color,
    textShadow: Shadow?
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentWidth(horizontalAlignment)
    ) {
        ScreenTimeView(
            minutes = screenTimeMinutes,
            onClick = onScreenTimeClick,
            textColor = textColor,
            textShadow = textShadow
        )
    }
}
