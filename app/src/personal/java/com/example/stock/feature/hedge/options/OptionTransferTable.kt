package com.example.stock.feature.hedge.options

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.hedge.calc.HedgeMonthPaging
import com.example.stock.core.domain.hedge.calc.OptionTransferGrouping
import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.feature.hedge.common.HedgeDisplayModeToggle
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeMonthPager
import com.example.stock.feature.hedge.common.HedgeTwoAmountHeader
import com.example.stock.feature.hedge.common.HedgeTwoAmountRow

/**
 * 可花／買回紀錄的精簡表格（2026-12-23，樣式和已平倉 OptionClosedTable 一樣）：可花、買回現貨各一欄。
 * 彙總一頁一年、一個月一列，點開列出那個月的各筆；明細一頁一個月、一筆一列。
 * 每筆點一下展開備註、有沒有連動期貨出金，和「刪除」。左右箭頭換年或換月，只停在有紀錄的月份。
 * 放在可以捲動的詳細頁裡，所以用一般的 Column，不用 LazyColumn。
 */
@Composable
fun OptionTransferTable(
    transfers: List<OptionIncomeTransfer>,
    missingCoreTransferIds: Set<Long>,
    grouped: Boolean,
    onGroupedChange: (Boolean) -> Unit,
    onDelete: (OptionIncomeTransfer) -> Unit
) {
    val groups = remember(transfers) { OptionTransferGrouping.group(transfers) }
    // null = 最新的月份，這樣記了新月份的紀錄會直接看到；彙總和明細共用，切換時停在同一年
    var selectedMonth by rememberSaveable { mutableStateOf<String?>(null) }
    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    val months = groups.map { it.month }
    val current = HedgeMonthPaging.currentMonth(months, selectedMonth) ?: return
    val page = HedgeMonthPaging.page(months, current, byYear = grouped)
    val pageGroups = groups.filter { it.month in page.months }

    Column {
        HedgeDisplayModeToggle(
            grouped = grouped,
            onGroupedChange = onGroupedChange,
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
        )
        MissingCoreHint(transfers, missingCoreTransferIds)
        HedgeMonthPager(
            current = current,
            byYear = grouped,
            page = page,
            onSelect = { month -> selectedMonth = month.takeIf { it != months.first() } }
        )
        HedgeTwoAmountHeader(
            title = if (grouped) "月份" else "日期",
            first = OptionIncomeTransferKind.SPEND.label,
            second = OptionIncomeTransferKind.BUY_BACK.label
        )

        pageGroups.forEach { group ->
            if (grouped) {
                val key = "g:${group.month}"
                val isExpanded = expanded[key] == true
                HedgeTwoAmountRow(
                    title = HedgeFormat.contractMonth(group.month),
                    subtitle = if (isExpanded) "收合" else "${group.transfers.size} 筆",
                    first = group.spend,
                    second = group.buyBack,
                    onClick = { expanded[key] = !isExpanded }
                )
                if (isExpanded) {
                    group.transfers.forEach { transfer ->
                        Column(modifier = Modifier.padding(start = 12.dp)) {
                            TransferRow(transfer, transfer.id in missingCoreTransferIds, expanded, onDelete)
                        }
                    }
                }
                HorizontalDivider()
            } else {
                group.transfers.forEach { transfer ->
                    TransferRow(transfer, transfer.id in missingCoreTransferIds, expanded, onDelete)
                    HorizontalDivider()
                }
            }
        }
        HedgeTwoAmountRow(
            title = "合計",
            subtitle = "",
            first = pageGroups.sumOf { it.spend },
            second = pageGroups.sumOf { it.buyBack },
            onClick = null
        )
    }
}

/** 一筆可花／買回／捐款的備註與連動說明；捐款頁的清單也用這個 */
@Composable
internal fun TransferHints(transfer: OptionIncomeTransfer, isCoreMissing: Boolean) {
    if (transfer.note.isNotBlank()) HedgeHint(transfer.note)
    if (transfer.kind == OptionIncomeTransferKind.BUY_BACK) {
        when {
            isCoreMissing -> HedgeHint(
                "現貨帳戶裡那筆買進已經被刪掉了，這筆還算在已記的買回裡；不要的話把這筆也刪掉。",
                isError = true
            )
            transfer.coreTransactionId != null -> HedgeHint("舊紀錄，已一起記成現貨買進")
            transfer.futuresTransferId == null -> HedgeHint("只扣買回欠額，沒有連動期貨出金")
        }
    }
    if (transfer.futuresTransferId != null) HedgeHint("已一起記成期貨出金")
}

/** 現貨買進被刪掉的舊買回：說明收在展開的細節裡，所以先在表格上面提醒是哪幾筆 */
@Composable
private fun MissingCoreHint(transfers: List<OptionIncomeTransfer>, missingCoreTransferIds: Set<Long>) {
    val dates = transfers.filter { it.id in missingCoreTransferIds }.map { it.date.toString() }
    if (dates.isEmpty()) return
    HedgeHint("${dates.joinToString("、")} 的買回，現貨帳戶裡的買進已經被刪掉了，點開那筆看說明。", isError = true)
}

/** 一筆紀錄：金額放在自己那一欄，日期下面也寫類型；點開看備註、連動說明和刪除 */
@Composable
private fun TransferRow(
    transfer: OptionIncomeTransfer,
    isCoreMissing: Boolean,
    expanded: MutableMap<String, Boolean>,
    onDelete: (OptionIncomeTransfer) -> Unit
) {
    val key = "t:${transfer.id}"
    val isExpanded = expanded[key] == true
    Column {
        HedgeTwoAmountRow(
            title = "${transfer.date.monthNumber}/${transfer.date.dayOfMonth}",
            subtitle = transfer.kind.label,
            first = transfer.amount.takeIf { transfer.kind == OptionIncomeTransferKind.SPEND } ?: 0L,
            second = transfer.amount.takeIf { transfer.kind == OptionIncomeTransferKind.BUY_BACK } ?: 0L,
            onClick = { expanded[key] = !isExpanded }
        )
        if (isExpanded) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                TransferHints(transfer, isCoreMissing)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { onDelete(transfer) }) { Text("刪除") }
                }
            }
        }
    }
}
