package com.example.stock.feature.detail.component

import androidx.compose.ui.graphics.Color

// Detail頁面使用，讀取設定頁中的id來排序和決定顯示的數值及顏色
data class DashboardMetric(
    val id: String,      // 未來用來識別是哪一個欄位，方便存取排序設定
    val title: String,
    val value: String,
    val valueColor: Color = Color.Black // 允許個別設定顏色 (例如日損益是紅/綠色)
)
