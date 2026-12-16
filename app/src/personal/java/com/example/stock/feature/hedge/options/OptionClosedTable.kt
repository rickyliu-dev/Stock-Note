package com.example.stock.feature.hedge.options

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.hedge.calc.OptionClosedGrouping
import com.example.stock.core.domain.hedge.calc.OptionTakeProfitCalculator
import com.example.stock.core.domain.hedge.model.OptionSpreadRow
import com.example.stock.feature.hedge.common.HedgeDisplayModeToggle
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHeaderCell
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.hedgeProfitColor

/**
 * 已平倉價差的券商式精簡表格（2026-12-16，和期貨部位頁的已平倉一樣）：
 * 一組價差一列（類型、履約價、組數、已實現損益），點一下展開日期、收幾點、門檻、最大虧損獲利和操作按鈕。
 * 彙總照結算月份分組，點開一個月份列出那個月的各組，各組再點開才有操作按鈕。最下面是已實現損益合計。
 * 放在可以捲動的詳細頁裡，所以用一般的 Column，不用 LazyColumn。
 */
@Composable
fun OptionClosedTable(
    rows: List<OptionSpreadRow>,
    grouped: Boolean,
    onGroupedChange: (Boolean) -> Unit,
    onEdit: (OptionSpreadRow) -> Unit,
    onTakeProfit: (OptionSpreadRow) -> Unit
) {
    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    val groups = remember(rows, grouped) {
        if (grouped) OptionClosedGrouping.group(rows) else emptyList()
    }

    Column {
        HedgeDisplayModeToggle(
            grouped = grouped,
            onGroupedChange = onGroupedChange,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )
        ClosedTableHeader()

        if (grouped) {
            groups.forEach { group ->
                val key = "g:${group.month}"
                val isExpanded = expanded[key] == true
                CompactRow(
                    title = HedgeFormat.contractMonth(group.month),
                    subtitle = if (isExpanded) "收合" else "${group.rows.size} 筆",
                    strikes = "",
                    sets = group.sets,
                    pnl = group.realizedPnl,
                    onClick = { expanded[key] = !isExpanded }
                )
                if (isExpanded) {
                    group.rows.forEach { row ->
                        val memberKey = "s:${row.spread.id}"
                        val memberExpanded = expanded[memberKey] == true
                        Column(modifier = Modifier.padding(start = 12.dp)) {
                            SpreadRow(
                                row = row,
                                isExpanded = memberExpanded,
                                onClick = { expanded[memberKey] = !memberExpanded },
                                onEdit = onEdit,
                                onTakeProfit = onTakeProfit
                            )
                        }
                    }
                }
                HorizontalDivider()
            }
        } else {
            rows.forEach { row ->
                val key = "s:${row.spread.id}"
                val isExpanded = expanded[key] == true
                SpreadRow(
                    row = row,
                    isExpanded = isExpanded,
                    onClick = { expanded[key] = !isExpanded },
                    onEdit = onEdit,
                    onTakeProfit = onTakeProfit
                )
                HorizontalDivider()
            }
        }

        val total = OptionClosedGrouping.totalPnl(rows)
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp)) {
            HedgeLabelValue(
                label = "已實現損益合計",
                value = HedgeFormat.signedMoney(total),
                valueColor = hedgeProfitColor(total),
                emphasized = true
            )
        }
    }
}

@Composable
private fun ClosedTableHeader() {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HedgeHeaderCell("類型", TYPE_WEIGHT)
            HedgeHeaderCell("履約價", STRIKE_WEIGHT)
            HedgeHeaderCell("組數", SETS_WEIGHT, TextAlign.End)
            HedgeHeaderCell("已實現損益", PNL_WEIGHT, TextAlign.End)
        }
        HorizontalDivider()
    }
}

/** 明細的一列：精簡列＋點開後的細節 */
@Composable
private fun SpreadRow(
    row: OptionSpreadRow,
    isExpanded: Boolean,
    onClick: () -> Unit,
    onEdit: (OptionSpreadRow) -> Unit,
    onTakeProfit: (OptionSpreadRow) -> Unit
) {
    val spread = row.spread
    val date = spread.expiryDate ?: spread.closeDate
    Column {
        CompactRow(
            title = spread.type.label,
            subtitle = date?.let { "結算 ${it.monthNumber}/${it.dayOfMonth}" } ?: "",
            strikes = "${spread.sellStrike}／${spread.buyStrike}",
            sets = spread.sets,
            pnl = spread.realizedPnl,
            onClick = onClick
        )
        if (isExpanded) SpreadDetails(row, onEdit, onTakeProfit)
    }
}

@Composable
private fun CompactRow(
    title: String,
    subtitle: String,
    strikes: String,
    sets: Long,
    pnl: Long?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(TYPE_WEIGHT)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1)
            if (subtitle.isNotEmpty()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
        Text(
            text = strikes,
            modifier = Modifier.weight(STRIKE_WEIGHT),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1
        )
        Text(
            text = sets.toString(),
            modifier = Modifier.weight(SETS_WEIGHT),
            textAlign = TextAlign.End,
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            text = pnl?.let { HedgeFormat.signedMoney(it) } ?: "—",
            modifier = Modifier.weight(PNL_WEIGHT),
            textAlign = TextAlign.End,
            color = pnl?.let { hedgeProfitColor(it) } ?: Color.Unspecified,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/** 點開一組之後的細節：日期、收幾點、門檻、最大虧損獲利、取利，和修改、取利按鈕 */
@Composable
private fun SpreadDetails(
    row: OptionSpreadRow,
    onEdit: (OptionSpreadRow) -> Unit,
    onTakeProfit: (OptionSpreadRow) -> Unit
) {
    val spread = row.spread
    val figures = row.figures
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        HedgeLabelValue("進場", spread.openDate.toString())
        spread.expiryDate?.let { HedgeLabelValue("結算", it.toString()) }
        spread.closeDate?.let { HedgeLabelValue("出場", it.toString()) }
        HedgeLabelValue("收", "${HedgeFormat.priceInput(spread.premiumTimes100)} 點")
        HedgeLabelValue("提前平倉門檻", "${HedgeFormat.priceInput(figures.earlyCloseThresholdTimes100)} 點")
        HedgeLabelValue("最大虧損", HedgeFormat.money(figures.maxLoss))
        HedgeLabelValue("最大獲利", HedgeFormat.money(figures.maxProfit))
        spread.takeProfitAmount?.let { amount ->
            val reserve = OptionTakeProfitCalculator.reserve(amount, figures.maxLoss)
            HedgeHint("${spread.takeProfitDate} 取利 ${HedgeFormat.money(amount)}：預留金 ${HedgeFormat.money(reserve)}、可用 ${HedgeFormat.money(amount - reserve)}")
        }
        if (spread.note.isNotBlank()) HedgeHint(spread.note)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { onEdit(row) }) { Text("修改") }
            TextButton(onClick = { onTakeProfit(row) }) { Text(if (spread.hasTakenProfit) "改取利" else "取利") }
        }
    }
}

private const val TYPE_WEIGHT = 1.3f
private const val STRIKE_WEIGHT = 1.8f
private const val SETS_WEIGHT = 0.6f
private const val PNL_WEIGHT = 1.5f
