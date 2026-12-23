package com.example.stock.feature.hedge.debt

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.debt.PledgeRatioMode
import com.example.stock.core.ui.component.SelectChip
import com.example.stock.core.ui.component.dialog.InputDialog
import com.example.stock.core.ui.component.jsonSaver
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeNumberField

/**
 * 新增／修改一家質押公司（2026-12-23）：名稱、維持率算法、預設年利率。
 *
 * @param onDelete 修改時才有；不能刪時（還有質押）用 onResult 回原因
 */
@Composable
fun PledgeCompanyDialog(
    title: String,
    initial: PledgeCompanyForm,
    onDismiss: () -> Unit,
    onDelete: ((onResult: (String?) -> Unit) -> Unit)? = null,
    onConfirm: (form: PledgeCompanyForm, onResult: (String?) -> Unit) -> Unit
) {
    var form by rememberSaveable(stateSaver = jsonSaver<PledgeCompanyForm>()) { mutableStateOf(initial) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    fun update(next: PledgeCompanyForm) {
        form = next
        error = null
    }

    InputDialog(
        onDismiss = onDismiss,
        input = form,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = form.name,
                    onValueChange = { update(form.copy(name = it)) },
                    label = { Text("公司名稱") },
                    placeholder = { Text("例如 元大證金") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                HedgeNumberField(
                    value = form.rateText,
                    onValueChange = { update(form.copy(rateText = it)) },
                    label = "預設年利率（%，選填）",
                    decimal = true,
                    supportingText = "在這家新增質押時先帶入，每筆都能再改；改這裡不會動到已經記好的質押"
                )
                Text("維持率算法", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PledgeRatioMode.entries.forEach { option ->
                        SelectChip(
                            selected = form.ratioMode == option,
                            onClick = { update(form.copy(ratioMode = option)) },
                            label = { Text(option.label) }
                        )
                    }
                }
                HedgeHint(
                    when (form.ratioMode) {
                        PledgeRatioMode.COMBINED -> "整合：這家全部質押股票市值 ÷ 全部借款。"
                        PledgeRatioMode.SEPARATE -> "單筆：每一筆質押各自算。"
                    }
                )
                error?.let { HedgeHint(it, isError = true) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(form) { error = it } }) { Text("儲存") }
        },
        dismissButton = {
            Row {
                onDelete?.let { delete -> TextButton(onClick = { delete { error = it } }) { Text("刪除") } }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}
