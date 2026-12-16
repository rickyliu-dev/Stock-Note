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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.example.stock.navigation.FeatureEntry

/**
 * 底部分頁列的「更多」頁（2026-12-16）：分頁列放不下的功能列在這裡，點了進入該功能。
 * 現在 personal 剛好 5 格、Basic 3 格，都用不到這頁；之後功能變多才會出現。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    entries: List<FeatureEntry>,
    onOpen: (route: String) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("更多") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        }
    ) { innerPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            items(entries, key = { it.route }) { entry ->
                ListItem(
                    headlineContent = { Text(entry.title) },
                    leadingContent = { Icon(entry.icon, contentDescription = null) },
                    trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                    modifier = Modifier.clickable { onOpen(entry.route) }
                )
                HorizontalDivider()
            }
        }
    }
}
