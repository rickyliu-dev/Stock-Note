package com.example.stock.feature.detail.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.RecordedAmount
import com.example.stock.core.domain.lot.OpenLot
import com.example.stock.core.domain.model.LotProfit
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.ui.component.toCurrencyString
import com.example.stock.core.ui.component.getColor
import com.example.stock.core.ui.theme.LossColor
import com.example.stock.core.ui.theme.ProfitColor
import kotlin.math.abs
import kotlin.math.roundToLong

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionItemCard(
    transaction: TransactionItem,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    // 這筆買入的預估損益；null 代表不顯示 (賣出、已全數賣出、沒有報價或設定關閉)
    lotProfit: LotProfit? = null,
    // 庫存模式下這筆買入還在手上的部分；有值時股數與金額改顯示剩餘股數與剩餘成本
    holding: OpenLot? = null,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    var col1Title = "成交單價"
    var col1Value = "$ ${transaction.price.toCurrencyString(2)}"
    var col2Title = "成交股數"
    var col2Value = "${transaction.shares} 股"

    var totalTitle = if (transaction.type == TransactionType.BUY) "總支出" else "總收入"
    // 和算現金用同一個數字（舊的匯入紀錄可能有小數，一律捨去，不四捨五入）
    var totalValue = "$ ${RecordedAmount.normalize(transaction.symbol, transaction.total).toCurrencyString(0)}"

    when (transaction.type) {
        TransactionType.DIVIDEND -> {
            col1Title = "單股配息"
            col1Value = if (transaction.price > 0) "$ ${transaction.price.toCurrencyString(2)}" else "-"

            col2Title = "參與股數"
            col2Value = if (transaction.shares > 0) "${transaction.shares} 股" else "-"

            totalTitle = "實收現金股息"
            totalValue = "$ ${transaction.dividend.toCurrencyString(0)}"
        }

        TransactionType.STOCK_DIVIDEND -> {
            col1Title = "配股率"
            col1Value = if (transaction.price > 0) "${transaction.price}" else "-"

            col2Title = "參與除權"
            col2Value = if (transaction.participatingShares > 0) "${transaction.participatingShares} 股" else "-"

            totalTitle = "總配發股數"
            totalValue = "${transaction.shares} 股"
        }

        TransactionType.DEPOSIT -> {
            col1Title = "-"
            col1Value = "-"
            col2Title = "-"
            col2Value = "-"
            totalTitle = "存入金額"
            totalValue = "$ ${transaction.total.toCurrencyString(0)}"
        }

        TransactionType.WITHDRAW -> {
            col1Title = "-"
            col1Value = "-"
            col2Title = "-"
            col2Value = "-"
            totalTitle = "提出金額"
            totalValue = "$ ${transaction.total.toCurrencyString(0)}"
        }

        TransactionType.ADJUSTMENT -> {
            col1Title = "-"
            col1Value = "-"
            col2Title = "-"
            col2Value = "-"
            totalTitle = "調整後餘額"
            totalValue = "$ ${transaction.total.toCurrencyString(0)}"
        }

        else -> {
            // 買賣 (BUY, SELL) 維持上面的預設值，什麼都不用做！
        }
    }

    // 庫存模式：像券商庫存明細，顯示這筆買入目前剩下的股數與成本
    if (holding != null) {
        col2Title = "剩餘股數"
        col2Value = "${formatShares(holding.shares)} 股"
        totalTitle = "剩餘成本"
        totalValue = "$ ${holding.cost.toCurrencyString(0)}"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        if (compact) {
            // 精簡排版：單價、股數、金額排成一排
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                ) {
                    Surface(
                        color = transaction.type.getColor().copy(alpha = 0.15f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = transaction.type.label,
                            color = transaction.type.getColor(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Text(transaction.date.toString(), style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }

                Row(modifier = Modifier.fillMaxWidth()) {
                    DetailColumn(
                        title = col1Title,
                        value = col1Value,
                        modifier = Modifier.weight(1f)
                    )
                    DetailColumn(
                        title = col2Title,
                        value = col2Value,
                        alignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    )
                    DetailColumn(
                        title = totalTitle,
                        value = totalValue,
                        alignment = Alignment.End,
                        valueColor = transaction.type.getColor(),
                        valueWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (lotProfit != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    LotProfitRow(lotProfit, transaction.shares, showRemaining = holding == null)
                }

                if (transaction.note.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "📝 ${transaction.note}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else Column(modifier = Modifier.padding(16.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Surface(
                    color = transaction.type.getColor().copy(alpha = 0.15f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = transaction.type.label,
                        color = transaction.type.getColor(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(transaction.date.toString(), style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                DetailColumn(
                    title = col1Title,
                    value = col1Value
                )
                DetailColumn(
                    title = col2Title,
                    value = col2Value,
                    alignment = Alignment.CenterHorizontally
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), thickness = 0.5.dp, color = Color.LightGray)
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = totalTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.DarkGray
                )
                Text(
                    text = totalValue,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = transaction.type.getColor()
                )
            }

            if (lotProfit != null) {
                Spacer(modifier = Modifier.height(8.dp))
                LotProfitRow(lotProfit, transaction.shares, showRemaining = holding == null)
            }

            if (transaction.note.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text("📝 ${transaction.note}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            }
        }
    }
}

/** 預估損益 (不含息) 一行：左邊標籤，右邊金額與報酬率，紅賺綠賠 */
@Composable
private fun LotProfitRow(lotProfit: LotProfit, originalShares: Int, showRemaining: Boolean) {
    // 不到 0.5 元視為 0，避免顯示 "-0"
    val profit = if (abs(lotProfit.profit) < 0.5) 0.0 else lotProfit.profit
    val percent = if (profit == 0.0) 0.0 else lotProfit.profitPercent
    val color = when {
        profit > 0.5 -> ProfitColor
        profit < -0.5 -> LossColor
        else -> Color.Gray
    }
    val prefix = if (profit > 0.5) "+" else ""
    // 部分賣出或配股、分割後股數跟當初買入不同，標出目前還剩幾股
    // 平均成本法按比例扣會有小數股，畫面一律四捨五入成整數 (計算仍用原本的股數)
    val shownShares = lotProfit.remainingShares.roundToLong()
    val label = if (showRemaining && shownShares != originalShares.toLong()) {
        "預估損益 (不含息，目前 ${formatShares(lotProfit.remainingShares)} 股)"
    } else {
        "預估損益 (不含息)"
    }

    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color.Gray,
            modifier = Modifier.weight(1f, fill = false)
        )
        Text(
            text = "$prefix${profit.toCurrencyString(0)} ($prefix${percent.toCurrencyString(2)}%)",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1
        )
    }
}

/** 股數顯示一律四捨五入成整數 (平均成本法按比例扣會有小數股，計算仍用原本的股數) */
private fun formatShares(shares: Double): String = shares.roundToLong().toDouble().toCurrencyString(0)

@Composable
fun DetailColumn(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    alignment: Alignment.Horizontal = Alignment.Start,
    valueColor: Color = Color.Unspecified,
    valueWeight: FontWeight = FontWeight.Medium
) {
    Column(modifier = modifier, horizontalAlignment = alignment) {
        Text(title, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
        Spacer(modifier = Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = valueWeight, color = valueColor, maxLines = 1)
    }
}