package com.example.stock.core.ui.component.dialog

import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.DialogProperties

/**
 * 有欄位要填的對話框（2026-12-23）：點旁邊不會關掉，填到一半切換 App 不小心碰到也不會不見。
 *
 * - 取消按鈕：直接關（呼叫端在 [dismissButton] 自己呼叫 onDismiss）
 * - 系統返回：沒改過就直接關；改過先問「放棄修改？」
 *
 * 欄位的值要用 rememberSaveable 存（日期用 LocalDateSaver、整個表單用 jsonSaver），
 * 打開對話框的開關也是，這樣 App 在背景被系統收掉，回來時對話框和內容都還在。
 *
 * 只有確認或清單、沒有東西要填的對話框，用一般的 AlertDialog 就好。
 *
 * @param input 目前填的內容（例如 listOf(amount, note)），拿來和剛打開時比有沒有改過。
 *   打開後才由 App 自動帶入的值不要放進來，不然什麼都沒填也會問
 */
@Composable
fun InputDialog(
    onDismiss: () -> Unit,
    input: Any,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable (() -> Unit)? = null
) {
    // 按返回的當下要拿最新的內容來比
    val currentInput by rememberUpdatedState(input)
    val initialInput = rememberSaveable { input.toString() }
    var askingDiscard by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        // 點旁邊關掉了，會走到這裡的只有系統返回
        onDismissRequest = { if (currentInput.toString() == initialInput) onDismiss() else askingDiscard = true },
        title = title,
        text = text,
        confirmButton = confirmButton,
        dismissButton = dismissButton,
        properties = InputDialogProperties
    )

    if (askingDiscard) {
        DiscardChangesDialog(
            reason = "剛剛填的還沒儲存",
            onDiscard = {
                askingDiscard = false
                onDismiss()
            },
            onStay = { askingDiscard = false }
        )
    }
}

/** 點旁邊不關、系統返回照常；返回時自動儲存的設定對話框（雜項 15）直接用這個 */
val InputDialogProperties = DialogProperties(dismissOnClickOutside = false)
