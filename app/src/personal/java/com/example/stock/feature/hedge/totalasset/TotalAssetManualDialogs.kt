package com.example.stock.feature.hedge.totalasset

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.debt.DebtCalculator
import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.hedge.calc.HedgeMonthPaging
import com.example.stock.core.domain.totalasset.TotalAssetHistory
import com.example.stock.core.domain.totalasset.TotalAssetHistoryFilter
import com.example.stock.core.domain.totalasset.TotalAssetSnapshot
import com.example.stock.core.ui.component.LocalDateSaver
import com.example.stock.core.ui.component.SelectChip
import com.example.stock.core.ui.component.dialog.InputDialog
import com.example.stock.feature.hedge.common.HedgeConfirmDialog
import com.example.stock.feature.hedge.common.HedgeDateField
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeMonthPager
import com.example.stock.feature.hedge.common.HedgeNumberField
import kotlinx.datetime.LocalDate

/**
 * 新增或修改一筆手動整體資產紀錄（2026-12-22，區間漲跌右上「＋」、歷史清單的「修改」）。
 * 只填資產合計和負債，淨值自己算；負債空白時用負債紀錄推回那天（2026-12-24）。
 *
 * @param editing 修改時原本那筆（手動紀錄）；新增時 null
 * @param manualDates 已經有手動紀錄的日子（選到時提示會覆蓋）
 * @param recordedDates App 自動存過的日子（選到時提示圖會改用你填的）
 * @param debtRecords 質押和貸款紀錄，負債空白時推回那天用
 */
@Composable
fun ManualTotalAssetDialog(
    today: LocalDate,
    editing: TotalAssetSnapshot?,
    manualDates: Set<LocalDate>,
    recordedDates: Set<LocalDate>,
    debtRecords: List<DebtRecord>,
    onDismiss: () -> Unit,
    onConfirm: (
        date: LocalDate,
        totalText: String,
        debtText: String,
        previousDate: LocalDate?,
        onResult: (String?) -> Unit
    ) -> Unit
) {
    var date by rememberSaveable(stateSaver = LocalDateSaver) { mutableStateOf(editing?.date ?: today) }
    var totalText by rememberSaveable { mutableStateOf(editing?.total?.toString().orEmpty()) }
    var debtText by rememberSaveable {
        // 沒填負債的那筆再打開時還是空白；填 0 的顯示 0
        mutableStateOf(editing?.takeIf { !it.debtEstimated }?.debt?.toString().orEmpty())
    }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    val total = totalText.trim().replace(",", "").toLongOrNull()
    val estimatedDebt = remember(date, debtRecords) { DebtCalculator.totalDebt(debtRecords, date) }
    val debt = if (debtText.isBlank()) estimatedDebt else debtText.trim().replace(",", "").toLongOrNull()

    InputDialog(
        onDismiss = onDismiss,
        input = listOf(date, totalText, debtText),
        title = { Text(if (editing == null) "記一筆整體資產" else "修改手動紀錄") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HedgeDateField(label = "日期", date = date, onDateChange = { date = it; error = null })
                HedgeNumberField(
                    value = totalText,
                    onValueChange = { totalText = it; error = null },
                    label = "資產合計（元）",
                    supportingText = "不扣負債的總資產，要包含其他資產；這裡填多少就是多少，不會再加"
                )
                HedgeNumberField(
                    value = debtText,
                    onValueChange = { debtText = it; error = null },
                    label = "負債（元）",
                    supportingText = "質押＋貸款；空白就用負債紀錄推回那天，沒有負債填 0"
                )
                if (debtText.isBlank()) {
                    HedgeHint("推估這天的負債：${HedgeFormat.money(estimatedDebt)}。貸款在撥款日以前算 0，質押用現在的借款金額推，和實際不一樣時自己填比較準。")
                }
                if (total != null && debt != null) {
                    HedgeLabelValue("淨值", HedgeFormat.money(total - debt), emphasized = true)
                }
                if (date != editing?.date && date in manualDates) {
                    HedgeHint("這天已經記過一筆手動紀錄，存了會蓋掉它。")
                } else if (date in recordedDates) {
                    HedgeHint("這天 App 有自動記錄；存了以後圖會改用你填的，自動那筆留著，刪掉手動紀錄就會用回去。")
                }
                error?.let { HedgeHint(it, isError = true) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(date, totalText, debtText, editing?.date) { result ->
                        if (result == null) onDismiss() else error = result
                    }
                }
            ) { Text("儲存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/**
 * 過去紀錄清單（2026-12-22，區間漲跌右上時鐘）：由新到舊，可以篩全部／自動／手動（記住上次選的）。
 * 手動紀錄可以修改、刪除（刪除前確認）；自動紀錄只能看。
 * 2026-12-23：一頁一個月，左右箭頭換到有紀錄的年月（和可用資金頁的表格共用 HedgeMonthPager）。
 *
 * @param history 全部紀錄（同一天有手動時只有手動那筆），由新到舊
 * @param recordedDates App 自動存過的日子（刪手動紀錄時提示會改用自動那筆）
 * @param onRecalculateDebt 重算自動紀錄的負債（2026-12-24）；今天以前沒有自動紀錄時 null，不顯示按鈕
 */
@Composable
fun TotalAssetHistoryDialog(
    history: List<TotalAssetSnapshot>,
    recordedDates: Set<LocalDate>,
    filter: TotalAssetHistoryFilter,
    onFilterSelected: (TotalAssetHistoryFilter) -> Unit,
    onEdit: (TotalAssetSnapshot) -> Unit,
    onDelete: (LocalDate) -> Unit,
    onAdd: () -> Unit,
    onRecalculateDebt: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    var deleting by remember { mutableStateOf<TotalAssetSnapshot?>(null) }
    // null = 最新的月份；換篩選後那個月沒有紀錄時，改看比它早的最近一個月
    var selectedMonth by rememberSaveable { mutableStateOf<String?>(null) }
    val rows = TotalAssetHistory.filter(history, filter)
    val months = rows.map { HedgeMonthPaging.monthOf(it.date) }.distinct()
    val current = HedgeMonthPaging.currentMonth(months, selectedMonth)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("過去紀錄") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TotalAssetHistoryFilter.entries.forEach { option ->
                        SelectChip(
                            selected = filter == option,
                            onClick = { onFilterSelected(option) },
                            label = { Text(option.label) }
                        )
                    }
                }
                if (current == null) {
                    HedgeHint(
                        when (filter) {
                            TotalAssetHistoryFilter.MANUAL -> "還沒有手動紀錄，按「記一筆」補過去的資產。"
                            else -> "還沒有紀錄。"
                        }
                    )
                } else {
                    HedgeMonthPager(
                        current = current,
                        byYear = false,
                        page = HedgeMonthPaging.page(months, current, byYear = false),
                        onSelect = { month -> selectedMonth = month.takeIf { it != months.first() } }
                    )
                    // 換月份時捲回最上面
                    key(current) {
                        // 對話框裡不放 LazyColumn（AlertDialog 會量內容高度，LazyColumn 不支援），一頁最多一個月，直接排
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 370.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            rows.filter { HedgeMonthPaging.monthOf(it.date) == current }.forEach { row ->
                                HistoryRow(row = row, onEdit = { onEdit(row) }, onDelete = { deleting = row })
                                HorizontalDivider()
                            }
                        }
                    }
                }
                HedgeHint("同一天自動和手動都有時，圖用手動那筆，清單也只列手動那筆。")
            }
        },
        confirmButton = {
            TextButton(onClick = onAdd) { Text("記一筆") }
        },
        dismissButton = {
            if (onRecalculateDebt != null) TextButton(onClick = onRecalculateDebt) { Text("重算負債") }
            TextButton(onClick = onDismiss) { Text("關閉") }
        }
    )

    deleting?.let { row ->
        HedgeConfirmDialog(
            title = "刪除手動紀錄",
            message = "刪掉 ${row.date} 的手動紀錄（資產 ${HedgeFormat.money(row.total)}、淨值 ${HedgeFormat.money(row.net)}）？" +
                if (row.date in recordedDates) "這天 App 有自動紀錄，刪掉後圖會改用它。" else "",
            onConfirm = {
                onDelete(row.date)
                deleting = null
            },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun HistoryRow(row: TotalAssetSnapshot, onEdit: () -> Unit, onDelete: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(row.date.toString(), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(
                if (row.manual) "手動" else "自動",
                style = MaterialTheme.typography.labelMedium,
                color = if (row.manual) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            "資產 ${HedgeFormat.money(row.total)}　淨值 ${HedgeFormat.money(row.net)}",
            style = MaterialTheme.typography.bodyMedium
        )
        if (row.manual && row.debtEstimated) HedgeHint("負債 ${HedgeFormat.money(row.debt ?: 0L)}（推估）")
        if (row.manual) {
            Row {
                TextButton(onClick = onEdit) { Text("修改") }
                TextButton(onClick = onDelete) { Text("刪除") }
            }
        }
    }
}
