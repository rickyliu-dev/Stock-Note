package com.example.stock.feature.hedge.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.hedge.model.HedgeInputException
import kotlinx.coroutines.launch

/**
 * 執行一個「使用者送出輸入」的動作，並把結果回報給畫面：
 * 成功時 onResult(null)，輸入不合法時 onResult(可以直接顯示的原因)。
 */
fun ViewModel.launchHedgeInput(onResult: (String?) -> Unit, block: suspend () -> Unit) {
    viewModelScope.launch {
        val error = try {
            block()
            null
        } catch (e: HedgeInputException) {
            e.reason
        }
        onResult(error)
    }
}
