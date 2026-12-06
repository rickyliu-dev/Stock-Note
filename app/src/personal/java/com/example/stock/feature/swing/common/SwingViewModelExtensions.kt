package com.example.stock.feature.swing.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.swing.model.SwingInputException
import kotlinx.coroutines.launch

/**
 * 執行一個「使用者送出輸入」的動作，並把結果回報給畫面（卡 41）：
 * 成功時 onResult(null)，輸入不合法時 onResult(可以直接顯示的原因)。
 */
fun ViewModel.launchSwingInput(onResult: (String?) -> Unit, block: suspend () -> Unit) {
    viewModelScope.launch {
        val error = try {
            block()
            null
        } catch (e: SwingInputException) {
            e.reason
        }
        onResult(error)
    }
}
