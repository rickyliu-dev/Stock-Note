package com.example.stock.feature.setting.twStock

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.stock.feature.detail.component.DashboardGrid
import com.example.stock.core.ui.component.item.DashboardMetric
import com.example.stock.core.ui.theme.themedColor

/**
 * 「自訂儀表板版面」的預覽：只畫詳情頁下方的看板格子 (示範數字)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardPreviewSheet(
    metrics: List<DashboardMetric>,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = themedColor(Color(0xFFF0F4F8), MaterialTheme.colorScheme.background) // 與詳情頁背景相同
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, bottom = 32.dp)
        ) {
            Text(
                text = "預覽（示範數字）",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 8.dp, bottom = 12.dp)
            )
            if (metrics.isEmpty()) {
                Text(
                    text = "目前沒有開啟任何項目",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray,
                    modifier = Modifier.padding(start = 8.dp)
                )
            } else {
                DashboardGrid(metrics = metrics)
            }
        }
    }
}
