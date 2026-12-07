package com.example.stock.core.ui.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding

/** 設定頁底部的小字「設定將於離開時自動儲存」（雜項 15，與台股設定一致） */
@Composable
fun AutoSaveNote(
    modifier: Modifier = Modifier,
    text: String = "設定將於離開時自動儲存"
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = Color.Gray,
        modifier = modifier.padding(top = 8.dp)
    )
}
