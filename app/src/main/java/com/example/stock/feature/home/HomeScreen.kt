package com.example.stock.feature.home

import com.example.stock.feature.home.asset.AssetRecomputeReminderCard
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.stock.core.ui.component.item.StockRowItem
import com.example.stock.feature.home.component.DashboardHeader
import com.example.stock.feature.home.dividend.HomeDividendReminderCard
import com.example.stock.core.domain.model.Account
import com.example.stock.core.domain.model.HomeSortOrder
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.ui.theme.themedColor
import com.example.stock.feature.home.component.PortfolioSummary
import com.example.stock.feature.home.component.StockDisplayItem
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first

import com.example.stock.navigation.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: StockViewModel = hiltViewModel(),
    mainViewModel: MainViewModel,
    onNavigateToDetail: (String) -> Unit,
    onNavigateToAdd: () -> Unit,
    onNavigateToFeature: (String) -> Unit
) {
    // 從 VM 觀察資料
    val assetDistribution by viewModel.assetDistribution.collectAsStateWithLifecycle()
    val assetHistory by viewModel.assetHistory.collectAsStateWithLifecycle()
    val assetRange by viewModel.assetRange.collectAsStateWithLifecycle()
    val isUpdating by viewModel.isUpdating.collectAsStateWithLifecycle()
    val activeList by viewModel.activeStockList.collectAsStateWithLifecycle()
    val closedList by viewModel.closedStockList.collectAsStateWithLifecycle()
    val isCashEnabled by viewModel.isCashManagementEnabled.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val activeTotalCount by viewModel.activeTotalCount.collectAsStateWithLifecycle()
    val closedTotalCount by viewModel.closedTotalCount.collectAsStateWithLifecycle()
    val homeSort by viewModel.homeSort.collectAsStateWithLifecycle()
    val quoteLabels by viewModel.quoteLabels.collectAsStateWithLifecycle()
    val showQuoteLabel by viewModel.showQuoteLabel.collectAsStateWithLifecycle()
    val assetChartMode by viewModel.assetChartMode.collectAsStateWithLifecycle()
    val showLastUpdateTime by viewModel.showLastUpdateTime.collectAsStateWithLifecycle()
    var showSortMenu by remember { mutableStateOf(false) }

    // 下拉更新的轉圈只在下拉觸發時顯示；點右上角按鈕時按鈕自己會轉圈
    var isPullRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(isPullRefreshing) {
        if (isPullRefreshing) {
            // updateAllPrices() 會先同步把 isUpdating 設成 true，這裡等它變回 false 再收起轉圈
            viewModel.isUpdating.first { updating -> !updating }
            isPullRefreshing = false
        }
    }

    // 這裡的 lifecycle 是首頁這個導覽目的地的：離開首頁或切到背景就停止輪詢
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, viewModel) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.pollQuotes() }
    }

    // 多選模式
    val isSelectionMode = viewModel.isSelectionMode
    val selectedSymbols = viewModel.selectedSymbols
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var targetAccountForMove by remember { mutableStateOf<com.example.stock.core.domain.model.Account?>(null) }

    // 2. 🟢 從 MainViewModel 觀察現在選中哪個分頁 (0 = 持有中, 1 = 已清倉)
    val selectedTabIndex by mainViewModel.selectedTabIndex.collectAsStateWithLifecycle()
    val lastUpdateTimestamp by viewModel.lastUpdateTimestamp.collectAsStateWithLifecycle()

    // 格式化最後更新時間
    val lastUpdateText = remember(lastUpdateTimestamp) {
        if (lastUpdateTimestamp == 0L) "尚未更新"
        else {
            val sdf = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
            "最後更新: ${sdf.format(java.util.Date(lastUpdateTimestamp))}"
        }
    }

    // 決定現在要顯示哪個清單
    val currentList = if (selectedTabIndex == 0) activeList else closedList

    // 刪除整支股票的狀態
    var stockToDelete by remember { mutableStateOf<String?>(null) }

    val snackBarHostState = remember { SnackbarHostState() }


    // 初始化 Toast 監聽
    LaunchedEffect(Unit) {
        viewModel.toastMessage.collectLatest { message ->
            snackBarHostState.currentSnackbarData?.dismiss()
            snackBarHostState.showSnackbar(
                message = message,
                actionLabel = "確定",
                duration = SnackbarDuration.Short
            )
        }
    }

    val summary by viewModel.portfolioSummary.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()

    // 分頁數量：平常顯示總數，搜尋時顯示「符合筆數/總數」
    val isSearching = searchQuery.isNotBlank()
    val activeCountText = if (isSearching) "${activeList.size}/$activeTotalCount" else "$activeTotalCount"
    val closedCountText = if (isSearching) "${closedList.size}/$closedTotalCount" else "$closedTotalCount"

    // 帳戶相關
    val allAccounts by viewModel.allAccounts.collectAsStateWithLifecycle()
    val currentAccountId by viewModel.currentAccountId.collectAsStateWithLifecycle()
    var showAccountMenu by remember { mutableStateOf(false) }
    val currentAccount = allAccounts.find { it.id == currentAccountId }
    val currentAccountName = currentAccount?.name ?: "預設帳戶"

    val isCumulative by viewModel.isCumulative.collectAsStateWithLifecycle()
    val displayProfit = if (isCumulative) {
        summary.cumulativeProfit
    } else {
        summary.unrealizedProfit
    }

    val includeDividends by viewModel.includeDividends.collectAsStateWithLifecycle()

    // flavor 的「進入帳戶」插入點（卡 41，basic 為空）：讀完目前帳戶才呼叫，避免先用預設帳戶 id 判斷
    if (!isLoading) {
        mainViewModel.accountPrompts.forEach { prompt ->
            prompt.Content(accountId = currentAccountId, onNavigate = onNavigateToFeature)
        }
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(
                hostState = snackBarHostState,
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentWidth(Alignment.CenterHorizontally)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    actionColor = MaterialTheme.colorScheme.inversePrimary,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .padding(16.dp)
                        .wrapContentWidth(Alignment.CenterHorizontally)
                )
            }
        },
        topBar = {
            if (isSelectionMode) {
                TopAppBar(
                    title = { Text("已選取 ${selectedSymbols.size} 支股票") },
                    navigationIcon = {
                        IconButton(onClick = { viewModel.exitSelectionMode() }) {
                            Icon(Icons.Default.Close, contentDescription = "取消")
                        }
                    },
                    actions = {
                        IconButton(onClick = { showMoveDialog = true }) {
                            Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = "移動至其他帳戶")
                        }
                        IconButton(onClick = { showDeleteConfirmDialog = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "刪除股票", tint = MaterialTheme.colorScheme.error)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )
            } else {
                TopAppBar(
                    title = {
                        Box {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .padding(vertical = 4.dp)
                                    .clickable { showAccountMenu = true }
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.TrendingUp,
                                    null,
                                    tint = themedColor(Color.Red, MaterialTheme.colorScheme.secondary),
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                                Column {
                                    Text(
                                        "股記 StockNote",
                                        fontSize = 12.sp,
                                        color = Color.Gray
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            currentAccountName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp
                                        )
                                        Icon(Icons.Default.ArrowDropDown, null, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }

                            DropdownMenu(
                                expanded = showAccountMenu,
                                onDismissRequest = { showAccountMenu = false }
                            ) {
                                allAccounts.forEach { account ->
                                    DropdownMenuItem(
                                        text = { Text(account.name) },
                                        onClick = {
                                            viewModel.setCurrentAccount(account.id)
                                            showAccountMenu = false
                                        },
                                        trailingIcon = {
                                            if (account.id == currentAccountId) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { viewModel.updateAllPrices() },
                            enabled = !isUpdating
                        ) {
                            if (isUpdating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Default.Refresh, "Update")
                            }
                        }
                        // 統計、波段、避險、設定移到底部分頁列（2026-12-16），右上只留帳戶切換和重新整理
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onNavigateToAdd() },
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary
            ) { Icon(Icons.Default.Add, contentDescription = "新增交易") }
        }
    ) { innerPadding ->
        // 下拉更新（2026-12-16）：和右上角的重新整理按鈕做同一件事，多一個手段
        PullToRefreshBox(
            isRefreshing = isPullRefreshing,
            onRefresh = {
                viewModel.updateAllPrices()
                isPullRefreshing = true
            },
            modifier = Modifier.fillMaxSize().padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().background(themedColor(Color(0xFFF5F5F5), MaterialTheme.colorScheme.background)),
                // 底部留白，讓最後一筆紀錄不被右下角的「＋」按鈕擋住（與 personal 的期貨部位、維持率紀錄頁一致）
                contentPadding = PaddingValues(bottom = 88.dp)
            ) {
                item {
                    DashboardHeader(
                        totalAssets = summary.totalAssets,
                        cashBalance = summary.cashBalance,
                        totalProfit = displayProfit,
                        dailyProfit = summary.dailyProfit,
                        isCumulative = isCumulative,
                        onToggleMode = { viewModel.toggleProfitMode() },
                        includeDividends = includeDividends,
                        onToggleDividends = { isChecked ->
                            viewModel.toggleIncludeDividends(isChecked)
                        },
                        assetDistribution = assetDistribution,
                        assetHistory = assetHistory,
                        selectedTimeRange = assetRange,
                        isCashEnabled = isCashEnabled,
                        onCashClick = { onNavigateToDetail("CASH") },
                        assetChartMode = assetChartMode,
                        onAssetChartModeSelected = { mode -> viewModel.selectAssetChartMode(mode) },
                        onTimeRangeSelected = { range -> viewModel.selectAssetRange(range) }
                    )
                }

                // 資產走勢重算提醒（2026-12-18）：交易改動後才出現，沒有時不佔位置
                item {
                    AssetRecomputeReminderCard()
                }

                // 配息提醒（2026-12-15，Basic、Pro 都有）：沒有提醒時不佔位置
                item {
                    HomeDividendReminderCard()
                }

                // 🔍 搜尋欄位
                item {
                    val searchFieldColor = themedColor(Color(0xFFF3F4F6), MaterialTheme.colorScheme.surfaceContainerHigh)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        TextField(
                            value = searchQuery,
                            onValueChange = { viewModel.updateSearchQuery(it) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text(androidx.compose.ui.res.stringResource(com.example.stock.R.string.search_placeholder)) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                        Icon(Icons.Default.Close, contentDescription = "清除")
                                    }
                                }
                            },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = searchFieldColor,
                                unfocusedContainerColor = searchFieldColor,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )
                    }
                }

                // 🟢 3. 加入分頁標籤列 (TabRow)
                item {
                    Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 4.dp, end = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // 排序：點文字選排序依據，點箭頭切換由大到小 / 由小到大
                            Box {
                                TextButton(onClick = { showSortMenu = true }) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Sort,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = Color.Gray
                                    )
                                    Text(
                                        "排序：${homeSort.order.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.Gray,
                                        modifier = Modifier.padding(start = 4.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false }
                                ) {
                                    HomeSortOrder.entries.forEach { order ->
                                        DropdownMenuItem(
                                            text = { Text(order.label) },
                                            onClick = {
                                                viewModel.setHomeSort(homeSort.copy(order = order))
                                                showSortMenu = false
                                            },
                                            trailingIcon = {
                                                if (order == homeSort.order) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.secondary
                                                    )
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                            if (homeSort.order != HomeSortOrder.DEFAULT) {
                                IconButton(
                                    onClick = { viewModel.setHomeSort(homeSort.copy(descending = !homeSort.descending)) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = if (homeSort.descending) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                                        contentDescription = if (homeSort.descending) "由大到小" else "由小到大",
                                        modifier = Modifier.size(18.dp),
                                        tint = Color.Gray
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            if (showLastUpdateTime && lastUpdateTimestamp > 0) {
                                Text(
                                    text = lastUpdateText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Gray
                                )
                            }
                        }
                        SecondaryTabRow(
                            selectedTabIndex = selectedTabIndex,
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.secondary,
                            indicator = {
                                TabRowDefaults.SecondaryIndicator(
                                    Modifier.tabIndicatorOffset(selectedTabIndex),
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        ) {
                            Tab(
                                selected = selectedTabIndex == 0,
                                onClick = { mainViewModel.selectTab(0) },
                                text = { Text(androidx.compose.ui.res.stringResource(com.example.stock.R.string.portfolio_active, activeCountText), fontWeight = if (selectedTabIndex == 0) FontWeight.Bold else FontWeight.Normal) }
                            )
                            Tab(
                                selected = selectedTabIndex == 1,
                                onClick = { mainViewModel.selectTab(1) },
                                text = { Text(androidx.compose.ui.res.stringResource(com.example.stock.R.string.portfolio_closed, closedCountText), fontWeight = if (selectedTabIndex == 1) FontWeight.Bold else FontWeight.Normal) }
                            )
                        }
                    }
                }

                // 🟢 4. 標題列 (根據 Tab 動態改變)
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(themedColor(Color(0xFFF8F8F8), MaterialTheme.colorScheme.surfaceContainer))
                            .padding(vertical = 8.dp, horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("股票/股數", modifier = Modifier.weight(1.2f), fontSize = 14.sp, color = Color.Gray)

                        if (selectedTabIndex == 0) {
                            Text("股價", modifier = Modifier.weight(1f), fontSize = 14.sp, color = Color.Gray, textAlign = TextAlign.End)
                            Text("均價", modifier = Modifier.weight(1f), fontSize = 14.sp, color = Color.Gray, textAlign = TextAlign.End)
                            Text(
                                text = if (isCumulative) "總損益" else "未實現損益",
                                modifier = Modifier.weight(1.1f),
                                fontSize = 14.sp,
                                color = Color.Gray,
                                textAlign = TextAlign.End
                            )
                        } else {
                            Text("現價", modifier = Modifier.weight(1f), fontSize = 14.sp, color = Color.Gray, textAlign = TextAlign.End)
                            Spacer(modifier = Modifier.weight(1f))
                            Text("總已實現損益", modifier = Modifier.weight(1.1f), fontSize = 14.sp, color = Color.Gray, textAlign = TextAlign.End)
                        }
                    }
                }

                val emptyMessage = when {
                    currentList.isNotEmpty() || isLoading -> null
                    searchQuery.isNotBlank() -> "找不到符合「${searchQuery.trim()}」的股票"
                    selectedTabIndex == 1 -> "目前沒有已清倉的股票"
                    else -> "目前沒有持股\n點右下角的 ＋ 新增第一筆交易"
                }

                if (emptyMessage != null) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = emptyMessage,
                                color = Color.Gray,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    items(currentList, key = { it.symbol }) { item ->
                        val isSelected = selectedSymbols.contains(item.symbol)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (isSelectionMode) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { viewModel.toggleSelection(item.symbol) },
                                    modifier = Modifier.padding(start = 16.dp)
                                )
                            }

                            StockRowItem(
                                name = item.name,
                                shares = item.shares,
                                currentPrice = item.currentPrice,
                                change = item.change,
                                changePercent = item.changePercent,
                                avgCost = item.avgCost,
                                profit = item.profit,
                                profitPercent = item.profitPercent,
                                subtitle = item.subtitle,
                                // 已出清的持股價格不再更新，不標示
                                // 顯示設定可關閉報價來源標籤
                                priceLabel = quoteLabels[item.symbol]?.takeIf { showQuoteLabel && item.shares > 0.0 },
                                onClick = {
                                    if (isSelectionMode) {
                                        viewModel.toggleSelection(item.symbol)
                                    } else {
                                        onNavigateToDetail(item.symbol)
                                    }
                                },
                                onLongClick = {
                                    if (!isSelectionMode) {
                                        viewModel.enterSelectionMode(item.symbol)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text(androidx.compose.ui.res.stringResource(com.example.stock.R.string.delete_confirm_title)) },
            text = { Text(androidx.compose.ui.res.stringResource(com.example.stock.R.string.delete_confirm_msg, selectedSymbols.size)) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteSelectedStocks()
                        showDeleteConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(androidx.compose.ui.res.stringResource(com.example.stock.R.string.confirm_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text(androidx.compose.ui.res.stringResource(com.example.stock.R.string.cancel))
                }
            }
        )
    }

    if (showMoveDialog) {
        AlertDialog(
            onDismissRequest = { showMoveDialog = false },
            title = { Text("選擇目標帳戶") },
            text = {
                Column {
                    allAccounts.forEach { account ->
                        val isCurrent = account.id == currentAccountId
                        ListItem(
                            modifier = Modifier.clickable(enabled = !isCurrent) {
                                targetAccountForMove = account
                                showMoveDialog = false
                            },
                            headlineContent = { 
                                Text(
                                    text = account.name + (if (isCurrent) " (當前帳戶)" else ""),
                                    color = if (isCurrent) Color.Gray else Color.Unspecified
                                ) 
                            },
                            supportingContent = { 
                                Text(
                                    text = account.currency,
                                    color = if (isCurrent) Color.Gray else Color.Unspecified
                                ) 
                            },
                            trailingContent = {
                                if (isCurrent) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.Gray)
                                }
                            }
                        )
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showMoveDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    targetAccountForMove?.let { account ->
        AlertDialog(
            onDismissRequest = { targetAccountForMove = null },
            title = { Text("確認移動股票") },
            text = { Text("確定要將選中的 ${selectedSymbols.size} 支股票移動到「${account.name}」嗎？") },
            confirmButton = {
                Button(onClick = {
                    viewModel.moveSelectedStocks(account.id)
                    targetAccountForMove = null
                }) {
                    Text("確定移動")
                }
            },
            dismissButton = {
                TextButton(onClick = { targetAccountForMove = null }) {
                    Text("取消")
                }
            }
        )
    }

    stockToDelete?.let { symbol ->
        AlertDialog(
            onDismissRequest = { stockToDelete = null },
            title = { Text("刪除股票") },
            text = { Text("確定要刪除 $symbol 的所有紀錄嗎？") },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteStock(symbol)
                    stockToDelete = null
                }) { Text("刪除") }
            },
            dismissButton = { TextButton(onClick = { stockToDelete = null }) { Text("取消") } }
        )
    }
}