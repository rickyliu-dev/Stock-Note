package com.example.stock.feature.addTransaction

import com.example.stock.core.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AddTransactionDraftTest {

    @Test
    fun `填到一半的交易存成文字再讀回來要一樣`() {
        val state = AddTransactionUiState(
            isLoading = false,
            type = TransactionType.SELL,
            symbol = "1234",
            displaySymbol = "1234",
            name = "測試股票",
            priceStr = "56.7",
            sharesStr = "1,000",
            feeStr = "20",
            note = "分批賣，\"第一批\"",
            priceError = true
        )
        assertEquals(state, AddTransactionUiState.fromDraft(state.toDraft()))
    }

    @Test
    fun `搜尋結果不存`() {
        val state = AddTransactionUiState(displaySymbol = "12", searchResults = listOf("1234" to "測試股票"))
        assertEquals(emptyList<Pair<String, String>>(), AddTransactionUiState.fromDraft(state.toDraft())?.searchResults)
    }

    @Test
    fun `沒有存過或格式不認得時回 null`() {
        assertNull(AddTransactionUiState.fromDraft(null))
        assertNull(AddTransactionUiState.fromDraft("不是 JSON"))
    }
}
