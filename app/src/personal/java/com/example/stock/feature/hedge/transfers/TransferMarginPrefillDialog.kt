package com.example.stock.feature.hedge.transfers

import androidx.compose.runtime.Composable
import com.example.stock.core.domain.hedge.model.MarginPrefill
import com.example.stock.feature.hedge.margin.MarginRecordDialog
import kotlinx.datetime.LocalDate

/**
 * 記錄出入金後「同時更新維持率紀錄？」（卡 56 已確認 7）：沿用 [MarginRecordDialog]，帶入預設值，可以改或略過。
 * 維持率紀錄只留最後一筆（雜項 25），所以按儲存等於用新數字蓋掉舊的那筆。
 */
@Composable
fun TransferMarginPrefillDialog(
    prefill: MarginPrefill,
    onDismiss: () -> Unit,
    onConfirm: (date: LocalDate, equityText: String, originalMarginText: String, note: String, onResult: (String?) -> Unit) -> Unit
) {
    MarginRecordDialog(
        today = prefill.date,
        defaultOriginalMarginTotal = prefill.originalMarginTotal,
        showMarginSetupHint = false,
        onDismiss = onDismiss,
        defaultEquity = prefill.equity,
        title = "同時更新維持率紀錄？",
        dismissText = "略過",
        message = "出入金後期貨權益已經變了。已帶入：權益總值 = 原本的權益總值 ∓ 這筆金額，原始保證金照舊；可以改，或按略過。",
        onConfirm = onConfirm
    )
}
