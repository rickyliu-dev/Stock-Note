package com.example.stock.feature.addTransaction

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.example.stock.core.domain.model.TransactionType

data class AddTransactionUiState(
    val isLoading: Boolean = true,
    val type: TransactionType = TransactionType.BUY,
    val symbol: String = "",
    val displaySymbol: String = "",
    val isSymbolReadOnly: Boolean = false,
    val name: String = "",
    val priceStr: String = "",
    val sharesStr: String = "",
    val feeStr: String = "",
    val taxStr: String = "",
    val totalStr: String = "",
    val yearStr: String = "",
    val monthStr: String = "",
    val dayStr: String = "",
    val dateError: Boolean = false,
    val symbolError: Boolean = false,
    val priceError: Boolean = false,
    val sharesError: Boolean = false,
    val feeError: Boolean = false,
    val taxError: Boolean = false,
    val totalError: Boolean = false,
    val note: String = "",
    val searchResults: List<Pair<String, String>> = emptyList(),
    val isCashManagementEnabled: Boolean = false
)
