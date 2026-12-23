package com.example.stock.feature.hedge.common

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.example.stock.core.domain.hedge.calc.HedgeMonthPage
import com.example.stock.core.domain.hedge.calc.HedgeMonthPaging

/**
 * 表格的年／月換頁列（2026-12-23）：左右箭頭換到有紀錄的上一頁、下一頁，中間是現在的年或年月；到頭的那一邊不能按。
 *
 * @param current 現在的月份，yyyyMM
 * @param byYear true = 一頁一年，false = 一頁一個月
 * @param onSelect 換頁後的月份
 */
@Composable
fun HedgeMonthPager(current: String, byYear: Boolean, page: HedgeMonthPage, onSelect: (String) -> Unit) {
    val unit = if (byYear) "年" else "月"
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { page.earlier?.let(onSelect) }, enabled = page.earlier != null) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "較早的$unit")
        }
        Text(
            text = hedgePageTitle(current, byYear),
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium
        )
        IconButton(onClick = { page.later?.let(onSelect) }, enabled = page.later != null) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "較晚的$unit")
        }
    }
}

/** 「2026 年」或「2026 年 12 月」 */
fun hedgePageTitle(month: String, byYear: Boolean): String {
    val year = HedgeMonthPaging.yearOf(month)
    return if (byYear) "$year 年" else "$year 年 ${month.removePrefix(year).toInt()} 月"
}
