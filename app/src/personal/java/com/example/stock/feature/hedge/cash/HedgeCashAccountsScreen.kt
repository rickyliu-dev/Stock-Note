package com.example.stock.feature.hedge.cash

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.domain.hedge.model.HedgeCashAccountRow
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeScaffold
import java.math.RoundingMode

/**
 * 現金帳戶頁（卡 29，架構 5.10）：勾選哪些帳戶的現金算進避險備用金池，頁尾顯示現金合計。
 * 只有新台幣、有開現金管理的帳戶能勾；其他帳戶灰色顯示原因。
 */
@Composable
fun HedgeCashAccountsScreen(
    onBack: () -> Unit,
    viewModel: HedgeCashAccountsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    HedgeScaffold(
        title = "現金帳戶",
        onBack = onBack,
        bottomBar = {
            if (uiState.rows != null) {
                Surface(tonalElevation = 3.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("現金合計", modifier = Modifier.weight(1f))
                        Text(
                            text = HedgeFormat.money(uiState.cashTotal),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { padding ->
        val rows = uiState.rows
        when {
            rows == null -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            rows.isEmpty() -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                HedgeHint("目前沒有任何帳戶。先在設定頁新增帳戶並開啟現金管理。")
            }

            else -> LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                item {
                    HedgeHint(
                        text = "勾選參與避險的現金帳戶：買現貨的錢和避險備用金放在同一個現金帳戶，" +
                            "勾選的現金會算進備用金池（總池 = 期貨權益 ＋ 現金）。波段帳戶不要勾。",
                        modifier = Modifier.padding(16.dp)
                    )
                }
                items(rows, key = { it.accountId }) { row ->
                    CashAccountRowItem(row = row, onIncludedChange = { viewModel.setIncluded(row, it) })
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun CashAccountRowItem(row: HedgeCashAccountRow, onIncludedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (row.isSelectable) 1f else 0.5f)
            .padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = row.included, onCheckedChange = onIncludedChange, enabled = row.isSelectable)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = row.name, style = MaterialTheme.typography.bodyLarge)
            row.disabledReason?.let { HedgeHint(it) }
        }
        row.cashBalance?.let { balance ->
            val amount = HedgeFormat.money(balance.setScale(0, RoundingMode.HALF_UP).toLong())
            Text(text = if (row.isSelectable) amount else "${row.currency} $amount")
        }
    }
}
