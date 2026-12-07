package com.example.stock.feature.detail.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stock.core.ui.component.item.DashboardMetric

/**
 * 個股詳情頁的看板 (一排三格)
 * 詳情頁與「自訂儀表板版面」的預覽共用同一個元件
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardGrid(
    metrics: List<DashboardMetric>,
    modifier: Modifier = Modifier
) {
    if (metrics.isEmpty()) return

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        maxItemsInEachRow = 3,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        metrics.forEach { metric ->
            SummaryItemCard(
                title = metric.title,
                value = metric.value,
                valueColor = metric.valueColor,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
