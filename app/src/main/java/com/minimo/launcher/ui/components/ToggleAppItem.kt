package com.minimo.launcher.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import dev.ebb.ui.SettingsSpacing
import dev.ebb.ui.SwitchMark
import dev.ebb.ui.settingsTextSize

@Composable
fun ToggleAppItem(
    modifier: Modifier,
    appName: String,
    isChecked: Boolean,
    // The work or private space badge to show, or null for none.
    @DrawableRes badgeRes: Int?,
    onToggleClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val size = settingsTextSize()
    Row(
        modifier = modifier
            .combinedClickable(
                role = Role.Switch,
                onClick = onToggleClick,
                onLongClick = onLongClick
            )
            .semantics { toggleableState = ToggleableState(isChecked) }
            .padding(horizontal = SettingsSpacing, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier
                .weight(1f)
                .padding(end = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                modifier = Modifier.weight(1f, fill = false),
                text = appName,
                fontSize = size,
                lineHeight = size * 1.25f
            )
            if (badgeRes != null) {
                Icon(
                    painter = painterResource(id = badgeRes),
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurface,
                    contentDescription = null
                )
            }
        }
        SwitchMark(isChecked)
    }
}
