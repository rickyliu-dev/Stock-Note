package com.example.stock.feature.hedge.totalasset

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.totalasset.OtherAsset
import com.example.stock.core.ui.component.LocalDateSaver
import com.example.stock.core.ui.component.dialog.InputDialog
import com.example.stock.feature.hedge.common.HedgeDateField
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeNumberField
import com.example.stock.feature.hedge.common.HedgeSectionCard
import kotlinx.datetime.LocalDate

/**
 * 其他資產（2026-12-24）：自己新增名稱和台幣金額，沒改就每天沿用；算進資產合計和淨值，不影響避險計算。
 *
 * @param assets 還在用的項目（刪除的不列）
 * @param defaultStartDate 新增時「從哪天開始算」的預設：App 第一筆自動紀錄那天
 */
@Composable
internal fun OtherAssetSection(
    assets: List<OtherAsset>,
    today: LocalDate,
    defaultStartDate: LocalDate,
    onSave: (
        id: Long?,
        name: String,
        amountText: String,
        startDate: LocalDate,
        isCash: Boolean,
        onResult: (String?) -> Unit
    ) -> Unit,
    onDelete: (id: Long, includePast: Boolean) -> Unit
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<Long?>(null) }

    HedgeSectionCard(
        title = "其他資產",
        actions = {
            IconButton(onClick = { adding = true }) {
                Icon(Icons.Default.Add, contentDescription = "新增其他資產")
            }
        }
    ) {
        if (assets.isEmpty()) {
            HedgeHint("App 沒有記到的資產，例如生活費、加密貨幣、美股，按「＋」自己填名稱和金額。沒改就每天沿用，會算進資產合計和淨值，不影響避險的計算。")
        }
        assets.forEachIndexed { index, asset ->
            if (index > 0) HorizontalDivider()
            HedgeLabelValue(asset.name, HedgeFormat.money(asset.latest.amount))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${asset.latest.date} 起的金額" + if (asset.isCash) "・現金" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { editingId = asset.id }) { Text("修改") }
                TextButton(onClick = { deletingId = asset.id }) { Text("刪除") }
            }
        }
    }

    val editing = assets.firstOrNull { it.id == editingId }
    if (adding || editing != null) {
        OtherAssetDialog(
            editing = editing,
            today = today,
            defaultStartDate = defaultStartDate,
            onDismiss = {
                adding = false
                editingId = null
            },
            onConfirm = onSave
        )
    }
    assets.firstOrNull { it.id == deletingId }?.let { asset ->
        DeleteOtherAssetDialog(
            asset = asset,
            onDismiss = { deletingId = null },
            onConfirm = { includePast ->
                onDelete(asset.id, includePast)
                deletingId = null
            }
        )
    }
}

/** @param editing 修改時原本的項目；新增時 null。開始日只有新增時能選 */
@Composable
private fun OtherAssetDialog(
    editing: OtherAsset?,
    today: LocalDate,
    defaultStartDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (
        id: Long?,
        name: String,
        amountText: String,
        startDate: LocalDate,
        isCash: Boolean,
        onResult: (String?) -> Unit
    ) -> Unit
) {
    var name by rememberSaveable { mutableStateOf(editing?.name.orEmpty()) }
    var amountText by rememberSaveable { mutableStateOf(editing?.latest?.amount?.toString().orEmpty()) }
    var startDate by rememberSaveable(stateSaver = LocalDateSaver) { mutableStateOf(editing?.startDate ?: defaultStartDate) }
    var isCash by rememberSaveable { mutableStateOf(editing?.isCash ?: false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    InputDialog(
        onDismiss = onDismiss,
        input = listOf(name, amountText, startDate, isCash),
        title = { Text(if (editing == null) "新增其他資產" else "修改其他資產") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("名稱") },
                    placeholder = { Text("例如 生活費") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                HedgeNumberField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = "金額（元）",
                    supportingText = "換成台幣的總額，沒改就每天沿用"
                )
                CheckRow(text = "這是現金", checked = isCash, onCheckedChange = { isCash = it; error = null })
                HedgeHint("生活費這種會存入、花掉的錢才勾：增減算出入金，不算賺賠。")
                if (editing != null && isCash != editing.isCash) HedgeHint("改勾選後，以前的增減也會照新的算；每天的合計不變。")
                when {
                    editing == null -> {
                        HedgeDateField(label = "從哪天開始算", date = startDate, onDateChange = { startDate = it; error = null })
                        HedgeHint("這天以後 App 自動記的資產都會加上這筆；自己手動填的日子照你填的，不會再加。")
                    }
                    editing.createdOn == today ->
                        HedgeHint("今天才新增的，改金額會從 ${editing.startDate} 起都用新的數字。")
                    isCash ->
                        HedgeHint("新的金額從今天起算，之前的日子不變。")
                    else ->
                        HedgeHint("新的金額從今天起算，之前的日子不變，差額算漲跌。錢都轉走或花完就改成 0，「扣掉出入金」不會算成賠。")
                }
                error?.let { HedgeHint(it, isError = true) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(editing?.id, name, amountText, startDate, isCash) { result ->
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

@Composable
private fun DeleteOtherAssetDialog(
    asset: OtherAsset,
    onDismiss: () -> Unit,
    onConfirm: (includePast: Boolean) -> Unit
) {
    var includePast by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("刪除「${asset.name}」") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (includePast) {
                        "從 ${asset.startDate} 起的金額都會拿掉，像沒加過一樣。自己手動填的日子不變。"
                    } else {
                        "從今天起不算這筆，過去的日子不變，走勢圖也不會算成虧損。"
                    }
                )
                if (!includePast && asset.latest.amount > 0L) {
                    HedgeHint("如果是賣掉後把錢存進有記的帳戶，先把金額改成 0 再刪，資產才不會多算那筆入金。")
                }
                CheckRow(text = "連過去一起刪（加錯的時候用）", checked = includePast, onCheckedChange = { includePast = it })
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(includePast) }) {
                Text("刪除", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/** 一列勾選：整列都能點 */
@Composable
private fun CheckRow(text: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(text, modifier = Modifier.padding(start = 8.dp))
    }
}
