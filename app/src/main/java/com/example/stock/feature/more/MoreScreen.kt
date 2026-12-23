package com.example.stock.feature.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.stock.navigation.NavPage

/**
 * 底部分頁列的「更多」頁（2026-12-16）：分頁列放不下的頁面列在這裡，點了進入。
 * 2026-12-18：順序照「設定 → 底部導覽列」，設定頁本身也可能在這裡。Basic 只有 3 頁，用不到這頁。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    pages: List<NavPage>,
    onOpen: (NavPage) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("更多") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            items(pages, key = { it.key }) { page ->
                ListItem(
                    headlineContent = { Text(page.title) },
                    leadingContent = { Icon(page.icon, contentDescription = null) },
                    trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                    modifier = Modifier.clickable { onOpen(page) }
                )
                HorizontalDivider()
            }
        }
    }
}
