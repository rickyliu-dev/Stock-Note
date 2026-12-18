package com.example.stock.feature.setting.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.model.AppThemeColor
import com.example.stock.core.ui.theme.swatch

/** 四種主題顏色；選了馬上存起來，整個 App 一起換 */
@Composable
fun ThemePickerDialog(
    current: AppThemeColor,
    onDismiss: () -> Unit,
    onPick: (AppThemeColor) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("主題顏色") },
        text = {
            Column {
                AppThemeColor.entries.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = option == current, role = Role.RadioButton, onClick = { onPick(option) }),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RadioButton(selected = option == current, onClick = null)
                        Box(Modifier.size(20.dp).background(option.swatch(), CircleShape))
                        Text(option.label)
                    }
                }
                Text(
                    text = "整個 App 一起換主色與底色；賺賠紅綠、維持率等狀態色不變。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("關閉") } }
    )
}
