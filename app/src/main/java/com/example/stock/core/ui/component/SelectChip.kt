package com.example.stock.core.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButtonColors
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 選項切換共用樣式（2026-12-18）：選中的那個要有框、配深一點的底色，一眼看出選的是哪個。
 * 原本 Material 3 的 FilterChip 選中時沒框、底色很淡，反而沒選的有框，容易看反。
 * app 裡所有單選／切換的 chip 都用 [SelectChip]，彙總／明細這種分段按鈕用 [SelectionStyle]。
 */
object SelectionStyle {
    /** 選中時的框線粗細 */
    val SelectedBorderWidth = 2.dp

    /** 沒選中時的框線粗細 */
    val BorderWidth = 1.dp

    /** 選中時的底色：主色疊在原本的底色上，比卡片深一點 */
    @Composable
    fun selectedContainerColor(): Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)

    /** 選中時的框線顏色 */
    @Composable
    fun selectedBorderColor(): Color = MaterialTheme.colorScheme.primary

    /** 分段按鈕（SegmentedButton）的顏色，和 [SelectChip] 一致 */
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun segmentedColors(): SegmentedButtonColors = SegmentedButtonDefaults.colors(
        activeContainerColor = selectedContainerColor(),
        activeContentColor = MaterialTheme.colorScheme.primary,
        activeBorderColor = selectedBorderColor()
    )

    /** 分段按鈕的框線：選中的粗一點 */
    @Composable
    fun segmentedBorder(selected: Boolean): BorderStroke =
        if (selected) {
            BorderStroke(SelectedBorderWidth, selectedBorderColor())
        } else {
            BorderStroke(BorderWidth, MaterialTheme.colorScheme.outline)
        }
}

/**
 * 單選／切換用的 chip：選中的有粗框和較深底色，沒選的只有細框。
 * @param accentColor 選中時用的顏色（框、底色、字），例如新增交易的買／賣顏色；不給就用主色
 */
@Composable
fun SelectChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    accentColor: Color? = null
) {
    val accent = accentColor ?: SelectionStyle.selectedBorderColor()
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier,
        enabled = enabled,
        leadingIcon = leadingIcon,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = accent.copy(alpha = 0.22f),
            selectedLabelColor = accent,
            selectedLeadingIconColor = accent
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = enabled,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outline,
            selectedBorderColor = accent,
            borderWidth = SelectionStyle.BorderWidth,
            selectedBorderWidth = SelectionStyle.SelectedBorderWidth
        )
    )
}
