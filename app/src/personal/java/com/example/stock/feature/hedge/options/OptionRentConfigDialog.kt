package com.example.stock.feature.hedge.options

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.hedge.model.OptionExpiryKind
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.ui.component.dialog.InputDialog
import com.example.stock.core.ui.component.jsonSaver
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeNumberField

/**
 * 選擇權收租的參數（卡 57）：每點金額、每口手續費、履約價距離幅度、虧損佔比上限、取利倍數，
 * 分配比例（取利、租金）和每年捐款目標。
 * 分配比例只給之後記錄的取利和平倉用，以前的照當時的比例（2026-12-23）。
 */
@Composable
fun OptionRentConfigDialog(
    config: OptionRentConfig,
    onDismiss: () -> Unit,
    onReset: () -> Unit,
    onConfirm: (form: OptionRentConfigForm, onResult: (String?) -> Unit) -> Unit
) {
    var form by rememberSaveable(stateSaver = jsonSaver<OptionRentConfigForm>()) { mutableStateOf(OptionRentConfigForm.from(config)) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    fun update(change: (OptionRentConfigForm) -> OptionRentConfigForm) {
        form = change(form)
        error = null
    }

    InputDialog(
        onDismiss = onDismiss,
        input = form,
        title = { Text("收租參數") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HedgeNumberField(
                    value = form.pointValue,
                    onValueChange = { v -> update { it.copy(pointValue = v) } },
                    label = "每點金額（元）",
                    supportingText = "台指選擇權 50"
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HedgeNumberField(
                        value = form.feeWednesday,
                        onValueChange = { v -> update { it.copy(feeWednesday = v) } },
                        label = OptionExpiryKind.WEDNESDAY.label,
                        modifier = Modifier.weight(1f)
                    )
                    HedgeNumberField(
                        value = form.feeFriday,
                        onValueChange = { v -> update { it.copy(feeFriday = v) } },
                        label = OptionExpiryKind.FRIDAY.label,
                        modifier = Modifier.weight(1f)
                    )
                    HedgeNumberField(
                        value = form.feeMonthly,
                        onValueChange = { v -> update { it.copy(feeMonthly = v) } },
                        label = OptionExpiryKind.MONTHLY.label,
                        modifier = Modifier.weight(1f)
                    )
                }
                HedgeHint("每口手續費（元）。新增價差時照種類帶入；改這裡只影響之後新增的，已經記好的不變。期交稅 App 自動算。")
                HorizontalDivider()
                HedgeNumberField(
                    value = form.distance,
                    onValueChange = { v -> update { it.copy(distance = v) } },
                    label = "履約價距離幅度（%）",
                    decimal = true
                )
                HedgeNumberField(
                    value = form.lossShare,
                    onValueChange = { v -> update { it.copy(lossShare = v) } },
                    label = "虧損佔比上限（%）",
                    decimal = true,
                    supportingText = "預設 33.33%（1/3）"
                )
                HedgeHint("風險預算 = 名目（Call 長方、Put 淨空單）× 履約價距離幅度 × 虧損佔比上限。")
                HedgeNumberField(
                    value = form.strikeInterval,
                    onValueChange = { v -> update { it.copy(strikeInterval = v) } },
                    label = "履約價間距（點）",
                    supportingText = "建議 SC／SP 取到這個點數的整數倍，預設 50"
                )
                HorizontalDivider()
                HedgeNumberField(
                    value = form.multiple,
                    onValueChange = { v -> update { it.copy(multiple = v) } },
                    label = "取利倍數",
                    decimal = true,
                    supportingText = "建議取利 = 這組最大虧損 × 倍數，預設 2"
                )
                HedgeNumberField(
                    value = form.takeProfitSpend,
                    onValueChange = { v -> update { it.copy(takeProfitSpend = v) } },
                    label = "取利：可花比例（%）",
                    decimal = true,
                    supportingText = "扣掉預留金後的取利、平倉退回的預留金都照這個分，其餘滾回備用金池，池子溢出才買回；預設 50%"
                )
                HorizontalDivider()
                HedgeNumberField(
                    value = form.rentKeep,
                    onValueChange = { v -> update { it.copy(rentKeep = v) } },
                    label = "租金：留存比例（%）",
                    decimal = true,
                    supportingText = "下次虧損的準備；預設 33.33%"
                )
                HedgeNumberField(
                    value = form.rentBuyBack,
                    onValueChange = { v -> update { it.copy(rentBuyBack = v) } },
                    label = "租金：買回比例（%）",
                    decimal = true,
                    supportingText = "這份滾回備用金池，池子溢出才買回；可花拿剩下的，預設 33.33%"
                )
                HedgeHint("租金 = 沒被突破時的結算損益。")
                HedgeHint("改取利或租金的比例，只影響之後記錄的取利和平倉；以前的照當時的比例，不會重算。")
                HorizontalDivider()
                HedgeNumberField(
                    value = form.donationTarget,
                    onValueChange = { v -> update { it.copy(donationTarget = v) } },
                    label = "每年捐款目標（元）",
                    supportingText = "從可花的錢撥到捐款帳戶；預設 3,600"
                )
                HedgeNumberField(
                    value = form.donationStartYear,
                    onValueChange = { v -> update { it.copy(donationStartYear = v) } },
                    label = "捐款從哪一年開始（西元年）",
                    supportingText = "空白 = 今年；填 2027 的話，明年以前捐款卡都算 2027 年"
                )
                error?.let { HedgeHint(it, isError = true) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(form) { error = it } }) { Text("儲存") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onReset) { Text("恢復預設") }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}
