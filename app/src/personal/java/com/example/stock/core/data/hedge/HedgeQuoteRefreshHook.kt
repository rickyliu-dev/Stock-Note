package com.example.stock.core.data.hedge

import android.util.Log
import com.example.stock.core.domain.QuoteRefreshHook
import com.example.stock.core.domain.hedge.usecase.RefreshFuturesDataUseCase
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

/**
 * 首頁「更新」時順便更新期貨價格與原始保證金（雜項 24）。1 小時內已抓過就不送請求；失敗只記 log，不影響首頁。
 * 由 HedgeRepositoryModule 用 @IntoSet 放進 Set<QuoteRefreshHook>。
 */
class HedgeQuoteRefreshHook @Inject constructor(
    private val refreshFuturesData: RefreshFuturesDataUseCase
) : QuoteRefreshHook {

    override suspend fun onQuotesRefreshed() {
        try {
            val result = refreshFuturesData()
            result.futures.error?.let { Log.w(TAG, "首頁更新期貨價格失敗：$it") }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "首頁更新期貨價格異常", e)
        }
    }

    private companion object {
        const val TAG = "HedgeQuoteRefreshHook"
    }
}
