package com.example.stock.feature.hedge.transfers

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.hedge.calc.FuturesCashTransferGrouping
import com.example.stock.core.domain.hedge.calc.HedgeMonthPaging
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.FuturesCashTransferRow
import com.example.stock.feature.hedge.common.HedgeDisplayModeToggle
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeMonthPager
import com.example.stock.feature.hedge.common.HedgeTwoAmountHeader
import com.example.stock.feature.hedge.common.HedgeTwoAmountRow
import com.example.stock.feature.hedge.common.hedgePageTitle

/**
 * 期貨出入金頁的清單（2026-12-28 起照年、月換頁，和可用資金頁的表格共用換頁列）。
 * 彙總一頁一年、一個月一列（入金、出金各一欄），點開列出那個月的各筆；明細一頁一個月。
 * 兩邊點一筆都是修改或刪除。獎勵帳戶餘額是全部紀錄算出來的，不跟著換頁變。
 *
 * @param rows 全部出入金，日期新的在前，不是空的
 * @param header 清單最上面不跟著換頁變的內容（獎勵帳戶餘額、說明）
 */
@Composable
internal fun FuturesCashTransferList(
    rows: List<FuturesCashTransferRow>,
    grouped: Boolean,
    onGroupedChange: (Boolean) -> Unit,
    onClick: (FuturesCashTransferRow) -> Unit,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit
) {
    val groups = remember(rows) { FuturesCashTransferGrouping.group(rows) }
    // null = 最新的月份，這樣記了新月份的紀錄會直接看到；彙總和明細共用，切換時停在同一年
    var selectedMonth by rememberSaveable { mutableStateOf<String?>(null) }
    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    val months = groups.map { it.month }
    val current = HedgeMonthPaging.currentMonth(months, selectedMonth) ?: return
    val page = HedgeMonthPaging.page(months, current, byYear = grouped)
    val pageGroups = groups.filter { it.month in page.months }
    val deposit = pageGroups.sumOf { it.deposit }
    val withdraw = pageGroups.sumOf { it.withdraw }

    // 底部留白，最後一列可以捲到新增鈕上面
    LazyColumn(modifier = modifier, contentPadding = PaddingValues(bottom = 96.dp)) {
        item(key = "header") { header() }
        item(key = "pager") {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                HedgeDisplayModeToggle(grouped = grouped, onGroupedChange = onGroupedChange)
                HedgeMonthPager(
                    current = current,
                    byYear = grouped,
                    page = page,
                    onSelect = { month -> selectedMonth = month.takeIf { it != months.first() } }
                )
            }
        }

        if (grouped) {
            item(key = "table") {
                HedgeTwoAmountHeader(
                    title = "月份",
                    first = FuturesCashTransferDirection.DEPOSIT.label,
                    second = FuturesCashTransferDirection.WITHDRAW.label,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
            pageGroups.forEach { group ->
                val isExpanded = expanded[group.month] == true
                item(key = "g:${group.month}") {
                    HedgeTwoAmountRow(
                        title = HedgeFormat.contractMonth(group.month),
                        subtitle = if (isExpanded) "收合" else "${group.rows.size} 筆",
                        first = group.deposit,
                        second = group.withdraw,
                        onClick = { expanded[group.month] = !isExpanded },
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 8.dp))
                }
                if (isExpanded) {
                    items(group.rows, key = { it.transfer.id }) { row ->
                        Column(modifier = Modifier.padding(start = 12.dp)) {
                            TransferRowItem(row = row, onClick = { onClick(row) })
                            HorizontalDivider()
                        }
                    }
                }
            }
            item(key = "total") {
                HedgeTwoAmountRow(
                    title = "合計",
                    subtitle = "",
                    first = deposit,
                    second = withdraw,
                    onClick = null,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        } else {
            items(pageGroups.flatMap { it.rows }, key = { it.transfer.id }) { row ->
                TransferRowItem(row = row, onClick = { onClick(row) })
                HorizontalDivider()
            }
            item(key = "total") {
                val title = hedgePageTitle(current, byYear = false)
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    HedgeLabelValue("$title${FuturesCashTransferDirection.DEPOSIT.label}合計", HedgeFormat.money(deposit))
                    HedgeLabelValue("$title${FuturesCashTransferDirection.WITHDRAW.label}合計", HedgeFormat.money(withdraw))
                }
            }
        }
    }
}

@Composable
private fun TransferRowItem(row: FuturesCashTransferRow, onClick: () -> Unit) {
    val transfer = row.transfer
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${transfer.date}　${transfer.direction.label}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text(HedgeFormat.money(transfer.amount), style = MaterialTheme.typography.titleMedium)
        }
        if (transfer.isShortProfit) {
            HedgeHint("空單取利：獎勵帳戶 ${HedgeFormat.money(transfer.rewardAmount)}，回現金帳戶 ${HedgeFormat.money(transfer.cashAmount)}")
        }
        if (transfer.hasCashLeg) {
            Text(
                text = row.accountName ?: "帳戶已刪除",
                style = MaterialTheme.typography.bodyMedium,
                color = if (row.isAccountDeleted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            // 2026-12-16：收租可花／撥捐款連動的出金只記期貨這邊，錢自己提領、在記帳軟體轉帳
            Text(
                text = "只記期貨出金，沒有記進現金帳戶",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (transfer.note.isNotBlank()) HedgeHint(transfer.note)
        if (row.isCoreTransactionMissing) HedgeHint("核心交易已不存在（現金帳戶那筆已被刪除）", isError = true)
        row.linkedOptionKind?.let { HedgeHint("連動收租「${it.label}」：改日期或金額時那筆跟著改，刪除時一起刪") }
    }
}
