package com.example.stock.feature.addTransaction

import com.example.stock.core.domain.model.TransactionType
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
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
) {
    /** 存成文字放進 SavedStateHandle（2026-12-23）；搜尋結果不存，重打代號就有 */
    fun toDraft(): String = Json.encodeToString(copy(searchResults = emptyList()))

    companion object {
        /** 讀回填到一半的內容；沒有、或格式不認得（例如 App 剛更新過）就回 null，照新開的頁面處理 */
        fun fromDraft(draft: String?): AddTransactionUiState? = draft?.let {
            try {
                Json.decodeFromString<AddTransactionUiState>(it)
            } catch (e: IllegalArgumentException) {
                // SerializationException 也是 IllegalArgumentException
                null
            }
        }
    }
}
