package com.example.stock.feature.hedge.options

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.model.OptionReserveClear
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadRow
import com.example.stock.core.ui.component.dialog.InputDialog
import com.example.stock.feature.hedge.common.HedgeConfirmDialog
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeNumberField

/**
 * 選擇權收租的對話框開關（卡 57）。原本放在選擇權收租頁裡，
 * 避險頁改版後選擇權變成避險頁的分頁，設定頁也要開「收租參數」，所以抽出來共用。
 *
 * 要填東西的對話框記 id 不記整筆（2026-12-23）：App 在背景被系統收掉再回來時，用 [Saver] 開回原本那個。
 */
@Stable
class OptionRentDialogState {
    var adding by mutableStateOf(false)
    var editingId by mutableStateOf<Long?>(null)
    var closingId by mutableStateOf<Long?>(null)
    var confirmDeleteSpread by mutableStateOf<OptionSpread?>(null)
    var showConfig by mutableStateOf(false)

    /** 手動輸入加權指數（抓不到時用） */
    var enteringIndex by mutableStateOf(false)
    var transferKind by mutableStateOf<OptionIncomeTransferKind?>(null)
    var confirmDeleteTransfer by mutableStateOf<OptionIncomeTransfer?>(null)
    var takingProfitId by mutableStateOf<Long?>(null)

    /** 虧損準備歸零前、還原前的確認 */
    var confirmClearReserve by mutableStateOf(false)
    var confirmUndoClear by mutableStateOf<OptionReserveClear?>(null)

    /** 可用資金詳細頁的「記錄取利」：有好幾組未平倉時先選哪一組 */
    var pickingTakeProfit by mutableStateOf(false)

    companion object {
        val Saver: Saver<OptionRentDialogState, Any> = listSaver(
            save = {
                listOf(it.adding, it.editingId, it.closingId, it.showConfig, it.enteringIndex, it.transferKind, it.takingProfitId)
            },
            restore = { saved ->
                OptionRentDialogState().apply {
                    adding = saved[0] as Boolean
                    editingId = saved[1] as Long?
                    closingId = saved[2] as Long?
                    showConfig = saved[3] as Boolean
                    enteringIndex = saved[4] as Boolean
                    transferKind = saved[5] as OptionIncomeTransferKind?
                    takingProfitId = saved[6] as Long?
                }
            }
        )
    }
}

@Composable
fun rememberOptionRentDialogState(): OptionRentDialogState =
    rememberSaveable(saver = OptionRentDialogState.Saver) { OptionRentDialogState() }

/** 選擇權收租的所有對話框；放在畫面最外層，由 [state] 決定開哪一個 */
@Composable
fun OptionRentDialogs(
    state: OptionRentDialogState,
    uiState: OptionRentUiState,
    viewModel: OptionRentViewModel
) {
    val overview = uiState.overview
    val pointValue = overview?.config?.pointValue ?: OptionRentConfig.DEFAULT.pointValue
    val rows = overview?.let { it.openRows + it.closedRows }.orEmpty()

    if (state.enteringIndex) {
        ManualIndexDialog(
            initial = uiState.index?.value?.toPlainString().orEmpty(),
            onDismiss = { state.enteringIndex = false },
            onConfirm = { text, onResult ->
                viewModel.setManualIndex(text) { error ->
                    onResult(error)
                    if (error == null) state.enteringIndex = false
                }
            }
        )
    }

    if (state.adding) {
        OptionSpreadDialog(
            initial = null,
            today = viewModel.today(),
            startClosed = false,
            pointValue = pointValue,
            onDismiss = { state.adding = false },
            index = uiState.index?.value,
            strikeDistanceBp = overview?.config?.strikeDistanceBp ?: OptionRentConfig.DEFAULT.strikeDistanceBp,
            strikeInterval = overview?.config?.strikeIntervalPoints ?: OptionRentConfig.DEFAULT.strikeIntervalPoints,
            onConfirm = { input, onResult ->
                viewModel.save(input) { error ->
                    onResult(error)
                    if (error == null) state.adding = false
                }
            }
        )
    }

    // 修改和平倉用同一個對話框；平倉時直接勾「已平倉」
    val target = (state.closingId ?: state.editingId)?.let { id -> rows.firstOrNull { it.spread.id == id }?.spread }
    if (target != null) {
        val isClosing = state.closingId != null
        val dismiss = {
            state.closingId = null
            state.editingId = null
        }
        OptionSpreadDialog(
            initial = target,
            today = viewModel.today(),
            startClosed = isClosing,
            pointValue = pointValue,
            onDismiss = dismiss,
            onDelete = if (isClosing) null else ({ state.confirmDeleteSpread = target }),
            onConfirm = { input, onResult ->
                viewModel.save(input) { error ->
                    onResult(error)
                    if (error == null) dismiss()
                }
            }
        )
    }

    state.confirmDeleteSpread?.let { spread ->
        HedgeConfirmDialog(
            title = "刪除這筆價差？",
            message = "${spread.openDate} ${spread.type.label} ${spread.sellStrike}／${spread.buyStrike} × ${spread.sets} 組。",
            onConfirm = {
                viewModel.deleteSpread(spread.id)
                state.confirmDeleteSpread = null
                state.editingId = null
            },
            onDismiss = { state.confirmDeleteSpread = null }
        )
    }

    if (state.showConfig && overview != null) {
        OptionRentConfigDialog(
            config = overview.config,
            onDismiss = { state.showConfig = false },
            onReset = {
                viewModel.resetConfig()
                state.showConfig = false
            },
            onConfirm = { form, onResult ->
                viewModel.saveConfig(form) { error ->
                    onResult(error)
                    if (error == null) state.showConfig = false
                }
            }
        )
    }

    if (state.transferKind == OptionIncomeTransferKind.BUY_BACK) {
        var defaultAccountId by remember { mutableStateOf<Long?>(null) }
        LaunchedEffect(Unit) { viewModel.loadDefaultBuyBackAccount { defaultAccountId = it } }
        OptionBuyBackDialog(
            today = viewModel.today(),
            owed = overview?.allocation?.buyBackOwed,
            cashAccounts = uiState.cashAccounts,
            defaultAccountId = defaultAccountId,
            onDismiss = { state.transferKind = null },
            onConfirm = { date, amountText, accountId, note, withFutures, onResult ->
                viewModel.recordBuyBack(date, amountText, accountId, note, withFutures) { error ->
                    onResult(error)
                    if (error == null) state.transferKind = null
                }
            }
        )
    }

    state.transferKind?.takeIf { it != OptionIncomeTransferKind.BUY_BACK }?.let { kind ->
        val allocation = overview?.allocation
        val owed = when (kind) {
            OptionIncomeTransferKind.SPEND -> allocation?.spendOwed
            OptionIncomeTransferKind.BUY_BACK -> allocation?.buyBackOwed
            OptionIncomeTransferKind.DONATE -> allocation?.donation?.remaining
        }
        OptionIncomeTransferDialog(
            today = viewModel.today(),
            initialKind = kind,
            initialAmount = owed,
            onDismiss = { state.transferKind = null },
            onConfirm = { date, selectedKind, amountText, note, withFutures, onResult ->
                viewModel.recordTransfer(date, selectedKind, amountText, note, withFutures) { error ->
                    onResult(error)
                    if (error == null) state.transferKind = null
                }
            }
        )
    }

    if (state.pickingTakeProfit && overview != null) {
        TakeProfitPickerDialog(
            rows = overview.openRows,
            onDismiss = { state.pickingTakeProfit = false },
            onPick = { row ->
                state.pickingTakeProfit = false
                state.takingProfitId = row.spread.id
            }
        )
    }

    val profitRow = rows.firstOrNull { it.spread.id == state.takingProfitId }
    if (profitRow != null && overview != null) {
        OptionTakeProfitDialog(
            row = profitRow,
            config = overview.config,
            today = viewModel.today(),
            onDismiss = { state.takingProfitId = null },
            onClear = { onResult ->
                viewModel.clearTakeProfit(profitRow.spread) { error ->
                    onResult(error)
                    if (error == null) state.takingProfitId = null
                }
            },
            onConfirm = { date, amountText, onResult ->
                viewModel.recordTakeProfit(profitRow.spread, date, amountText) { error ->
                    onResult(error)
                    if (error == null) state.takingProfitId = null
                }
            }
        )
    }

    state.confirmDeleteTransfer?.let { transfer ->
        HedgeConfirmDialog(
            title = "刪除這筆${transfer.kind.label}？",
            message = "${transfer.date} ${transfer.kind.label} ${HedgeFormat.money(transfer.amount)}。" +
                (if (transfer.coreTransactionId != null) "現貨帳戶裡那筆買進也會一起刪掉。" else "") +
                (if (transfer.futuresTransferId != null) "連動的期貨出金（有記進現金帳戶的話連同那筆入金）也會一起刪掉。" else ""),
            onConfirm = {
                viewModel.deleteTransfer(transfer.id)
                state.confirmDeleteTransfer = null
            },
            onDismiss = { state.confirmDeleteTransfer = null }
        )
    }

    if (state.confirmClearReserve && overview != null) {
        HedgeConfirmDialog(
            title = "虧損準備歸零？",
            message = "帳上的虧損準備 ${HedgeFormat.money(overview.allocation.lossReserveBalance)} 清成 0。" +
                "只清這個數字，可花欠額、買回欠額、維持率和期貨出入金都不變。要還原時點「怎麼算的」，最下面有歸零紀錄。",
            confirmText = "歸零",
            onConfirm = {
                viewModel.clearLossReserve()
                state.confirmClearReserve = false
            },
            onDismiss = { state.confirmClearReserve = false }
        )
    }

    state.confirmUndoClear?.let { clear ->
        HedgeConfirmDialog(
            title = "還原這次歸零？",
            message = "${clear.date} 歸零的 ${HedgeFormat.money(clear.amount)} 會加回虧損準備餘額，這筆紀錄會刪掉。",
            confirmText = "還原",
            onConfirm = {
                viewModel.undoReserveClear(clear.id)
                state.confirmUndoClear = null
            },
            onDismiss = { state.confirmUndoClear = null }
        )
    }
}

/** 「記錄取利」先選要記哪一組；每組只取利一次，已取利的會改成「改取利」 */
@Composable
private fun TakeProfitPickerDialog(
    rows: List<OptionSpreadRow>,
    onDismiss: () -> Unit,
    onPick: (OptionSpreadRow) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("記錄哪一組的取利？") },
        text = {
            Column {
                if (rows.isEmpty()) HedgeHint("沒有未平倉的價差。")
                rows.forEachIndexed { index, row ->
                    if (index > 0) HorizontalDivider()
                    val spread = row.spread
                    Text(
                        text = "${spread.type.label}　${spread.sellStrike}／${spread.buyStrike} × ${spread.sets} 組" +
                            if (spread.hasTakenProfit) "（已取利，改）" else "",
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(row) }
                            .padding(vertical = 14.dp)
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

/** 手動輸入加權指數：證交所抓不到時用，之後按「抓最新指數」會換回自動的 */
@Composable
private fun ManualIndexDialog(
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (text: String, onResult: (String?) -> Unit) -> Unit
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    InputDialog(
        onDismiss = onDismiss,
        input = text,
        title = { Text("手動輸入加權指數") },
        text = {
            Column {
                HedgeNumberField(value = text, onValueChange = { text = it; error = null }, label = "加權指數（點）", decimal = true)
                HedgeHint("用來算每組價差離 SC／BC 幾點。之後按「抓最新指數」會換回證交所的數字。")
                error?.let { HedgeHint(it, isError = true) }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(text) { error = it } }) { Text("儲存") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
