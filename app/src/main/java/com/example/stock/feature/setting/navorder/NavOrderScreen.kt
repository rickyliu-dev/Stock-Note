package com.example.stock.feature.setting.navorder

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * 設定 → 底部導覽列（2026-12-18）：排好所有頁面的順序。
 * 全部 5 個以內時都放在導覽列；超過時前 4 個在導覽列，其他照這個順序放在「更多」。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NavOrderScreen(
    onBack: () -> Unit,
    viewModel: NavOrderViewModel = hiltViewModel()
) {
    val pages by viewModel.pages.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("底部導覽列") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    TextButton(onClick = viewModel::resetToDefault) { Text("恢復預設") }
                }
            )
        }
    ) { padding ->
        val current = pages
        if (current == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }
        val hasMore = current.size > viewModel.maxItems
        val barCount = if (hasMore) viewModel.maxItems - 1 else current.size

        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
            item {
                Text(
                    text = if (hasMore) {
                        "前 $barCount 個放在底部導覽列，最後一格是「更多」，其他照下面的順序放在「更多」裡。按箭頭調整順序，馬上生效。"
                    } else {
                        "全部都放在底部導覽列，按箭頭調整順序，馬上生效。"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
            itemsIndexed(current, key = { _, page -> page.key }) { index, page ->
                if (index == 0) SectionTitle("導覽列")
                if (hasMore && index == barCount) SectionTitle("更多")
                ListItem(
                    headlineContent = { Text(page.title) },
                    leadingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${index + 1}", modifier = Modifier.padding(end = 12.dp))
                            Icon(page.icon, contentDescription = null)
                        }
                    },
                    trailingContent = {
                        Row {
                            IconButton(onClick = { viewModel.move(index, index - 1) }, enabled = index > 0) {
                                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "${page.title}往上移")
                            }
                            IconButton(
                                onClick = { viewModel.move(index, index + 1) },
                                enabled = index < current.lastIndex
                            ) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "${page.title}往下移")
                            }
                        }
                    }
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
    )
}
