package com.minimo.launcher.ui.home.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import com.minimo.launcher.R
import com.minimo.launcher.ui.theme.Dimens
import com.minimo.launcher.utils.Constants

@Composable
fun SearchItem(
    modifier: Modifier,
    searchState: TextFieldState,
    searchBarBorderPercent: Int,
    searchBarBackground: Boolean,
    onKeyboardDone: (() -> Unit)? = null,
    startPadding: Dp = Dimens.APP_HORIZONTAL_SPACING,
    endPadding: Dp = Dimens.APP_HORIZONTAL_SPACING,
    placeholderText: String = stringResource(R.string.search_app),
    wallpaperContentColor: Color? = null,
    wallpaperTextShadow: Shadow? = null,
    enabled: Boolean = true
) {
    val wallpaperTextColor = wallpaperContentColor
    val containerColor = if (searchBarBackground) {
        if (wallpaperTextColor != null) wallpaperTextColor.copy(alpha = 0.18f)
        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)
    } else {
        Color.Transparent
    }
    val textStyle = when {
        wallpaperTextColor != null -> LocalTextStyle.current.copy(
            color = wallpaperTextColor,
            shadow = wallpaperTextShadow
        )

        searchBarBackground -> LocalTextStyle.current.copy(
            color = MaterialTheme.colorScheme.onSurface,
            shadow = null
        )

        else -> LocalTextStyle.current
    }
    val textFieldColors = if (wallpaperTextColor != null) {
        OutlinedTextFieldDefaults.colors(
            focusedTextColor = wallpaperTextColor,
            unfocusedTextColor = wallpaperTextColor,
            cursorColor = wallpaperTextColor,
            focusedContainerColor = containerColor,
            unfocusedContainerColor = containerColor,
            focusedBorderColor = if (searchBarBackground) Color.Transparent else wallpaperTextColor,
            unfocusedBorderColor = if (searchBarBackground) Color.Transparent
            else wallpaperTextColor.copy(alpha = 0.7f),
            focusedPlaceholderColor = wallpaperTextColor.copy(alpha = 0.7f),
            unfocusedPlaceholderColor = wallpaperTextColor.copy(alpha = 0.7f)
        )
    } else {
        OutlinedTextFieldDefaults.colors(
            focusedContainerColor = containerColor,
            unfocusedContainerColor = containerColor,
            // With a background it needs no outline.
            focusedBorderColor = if (searchBarBackground) Color.Transparent else Color.Unspecified,
            unfocusedBorderColor = if (searchBarBackground) Color.Transparent else Color.Unspecified
        )
    }

    OutlinedTextField(
        state = searchState,
        enabled = enabled,
        placeholder = {
            Text(
                text = placeholderText,
                style = if (wallpaperTextColor != null) {
                    LocalTextStyle.current.copy(shadow = wallpaperTextShadow)
                } else {
                    LocalTextStyle.current
                }
            )
        },
        modifier = modifier
            .fillMaxWidth()
            .padding(start = startPadding, end = endPadding)
            .then(if (enabled) Modifier else Modifier.clearAndSetSemantics {}),
        lineLimits = TextFieldLineLimits.SingleLine,
        shape = if (searchBarBackground) CircleShape else searchBarShape(searchBarBorderPercent),
        textStyle = textStyle,
        // Keep the display-only preview identical to an unfocused, enabled search bar.
        colors = if (enabled) textFieldColors else textFieldColors.copy(
            disabledTextColor = textFieldColors.unfocusedTextColor,
            disabledContainerColor = textFieldColors.unfocusedContainerColor,
            disabledIndicatorColor = textFieldColors.unfocusedIndicatorColor,
            disabledPlaceholderColor = textFieldColors.unfocusedPlaceholderColor
        ),
        keyboardOptions = if (onKeyboardDone != null) {
            KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done
            )
        } else {
            KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
        },
        onKeyboardAction = if (onKeyboardDone != null) {
            { _ -> onKeyboardDone() }
        } else null
    )
}

@Composable
private fun searchBarShape(borderPercent: Int): Shape {
    // The 7% default keeps the original 4dp corners, including at larger font sizes.
    return if (borderPercent == Constants.DEFAULT_SEARCH_BAR_BORDER_PERCENT) {
        OutlinedTextFieldDefaults.shape
    } else {
        RoundedCornerShape(percent = borderPercent)
    }
}
