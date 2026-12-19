package com.example.stock.core.data.alert

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.stock.core.domain.alert.CheckMaintenanceAlertsUseCase
import com.example.stock.core.domain.alert.MaintenanceAlertPreferences
import com.example.stock.core.domain.hedge.calc.FuturesTradingSession
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.usecase.RefreshFuturesIntradayUseCase
import com.example.stock.core.domain.hedge.usecase.RefreshHedgeQuotesUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * 維持率通知的背景檢查（2026-12-19），由 [MaintenanceAlertSchedulerImpl] 每 30 分鐘排一次：
 * - 期貨交易時段（日盤、夜盤）才跑，其他時間價格不會變，直接結束。
 * - 日盤時段順便更新現貨報價（所有帳戶持股＋0050），再抓期貨即時價，然後檢查要不要通知。
 *   夜盤只抓期貨即時價（現貨沒在交易）。
 * - 抓報價失敗也照樣用快取的價格檢查；只記 log，不重試（下一輪再抓）。
 */
@HiltWorker
class MaintenanceAlertWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val preferences: MaintenanceAlertPreferences,
    private val refreshHedgeQuotes: RefreshHedgeQuotesUseCase,
    private val refreshFuturesIntraday: RefreshFuturesIntradayUseCase,
    private val checkAlerts: CheckMaintenanceAlertsUseCase,
    private val clock: HedgeClock
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!preferences.settingsFlow.first().anyEnabled) return Result.success()
        val now = clock.now().toLocalDateTime(TAIPEI)
        if (!FuturesTradingSession.isTrading(now)) return Result.success()

        if (FuturesTradingSession.isDaySession(now)) {
            runCatchingLogged("更新現貨報價") { refreshHedgeQuotes() }
        }
        runCatchingLogged("更新期貨即時價") { refreshFuturesIntraday() }
        runCatchingLogged("檢查維持率") { checkAlerts() }
        return Result.success()
    }

    private suspend fun runCatchingLogged(step: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "$step 失敗", e)
        }
    }

    private companion object {
        const val TAG = "MaintenanceAlertWorker"
        val TAIPEI = TimeZone.of("Asia/Taipei")
    }
}
