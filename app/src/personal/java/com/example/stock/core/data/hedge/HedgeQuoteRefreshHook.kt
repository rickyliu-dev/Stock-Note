package com.example.stock.core.data.hedge

import android.util.Log
import com.example.stock.core.domain.QuoteRefreshHook
import com.example.stock.core.domain.alert.CheckMaintenanceAlertsUseCase
import com.example.stock.core.domain.hedge.usecase.RefreshFuturesDataUseCase
import com.example.stock.core.domain.totalasset.RecordTotalAssetSnapshotUseCase
import com.example.stock.core.domain.widget.AssetWidgetUpdater
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

/**
 * 首頁「更新」時順便更新期貨價格與原始保證金（雜項 24）。1 小時內已抓過就不送請求；失敗只記 log，不影響首頁。
 * 2026-12-18：更新完再存今天的整體資產（含避險）一筆，所以每天打開首頁就會留下一個點。
 * 2026-12-19：最後檢查維持率通知（用剛更新的報價；通知沒開時什麼都不做），再重畫桌面小工具。
 * 由 HedgeRepositoryModule 用 @IntoSet 放進 Set<QuoteRefreshHook>。
 */
class HedgeQuoteRefreshHook @Inject constructor(
    private val refreshFuturesData: RefreshFuturesDataUseCase,
    private val recordTotalAsset: RecordTotalAssetSnapshotUseCase,
    private val checkMaintenanceAlerts: CheckMaintenanceAlertsUseCase,
    private val widgetUpdater: AssetWidgetUpdater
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
        // 期貨價格更新失敗也照樣存：估算權益數會用快取的價格
        try {
            recordTotalAsset()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "存整體資產失敗", e)
        }
        try {
            checkMaintenanceAlerts()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "檢查維持率通知失敗", e)
        }
        try {
            widgetUpdater.updateAll()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "更新桌面小工具失敗", e)
        }
    }

    private companion object {
        const val TAG = "HedgeQuoteRefreshHook"
    }
}
