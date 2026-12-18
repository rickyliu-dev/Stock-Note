package com.example.stock.feature.hedge.common

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import com.example.stock.core.ui.component.SelectionStyle
import com.example.stock.core.ui.theme.LossColor
import com.example.stock.core.ui.theme.ProfitColor

/**
 * 券商式精簡表格共用的小元件（雜項 28 的期貨部位頁；2026-12-16 選擇權已平倉也用同一套）。
 */

/** 彙總／明細切換（2026-12-18：選中的有粗框和較深底色，和 SelectChip 一樣） */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HedgeDisplayModeToggle(
    grouped: Boolean,
    onGroupedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    SingleChoiceSegmentedButtonRow(modifier = modifier) {
        SegmentedButton(
            selected = grouped,
            onClick = { onGroupedChange(true) },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            colors = SelectionStyle.segmentedColors(),
            border = SelectionStyle.segmentedBorder(selected = grouped),
            label = { Text("彙總") }
        )
        SegmentedButton(
            selected = !grouped,
            onClick = { onGroupedChange(false) },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            colors = SelectionStyle.segmentedColors(),
            border = SelectionStyle.segmentedBorder(selected = !grouped),
            label = { Text("明細") }
        )
    }
}

/** 表頭的一格 */
@Composable
fun RowScope.HedgeHeaderCell(text: String, weight: Float, align: TextAlign = TextAlign.Start) {
    Text(
        text = text,
        modifier = Modifier.weight(weight),
        textAlign = align,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1
    )
}

/** 台股慣例：賺錢紅色、賠錢綠色、0 用預設色 */
fun hedgeProfitColor(profit: Long): Color = when {
    profit > 0 -> ProfitColor
    profit < 0 -> LossColor
    else -> Color.Unspecified
}
