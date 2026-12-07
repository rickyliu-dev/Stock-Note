package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.FuturesTradingSession
import com.example.stock.core.domain.hedge.repository.HedgeClock
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * 期貨交易時段（日盤、夜盤）每 1 分鐘抓一次 MIS 即時價（雜項 24 第二段）；不在交易時段時每 5 分鐘看一次時間。
 * 不會自己結束：由畫面用 repeatOnLifecycle(STARTED) 呼叫，離開畫面或切到背景就取消。
 */
class PollFuturesIntradayUseCase @Inject constructor(
    private val refreshFuturesIntraday: RefreshFuturesIntradayUseCase,
    private val clock: HedgeClock
) {

    /** @param skip 回傳 true 時這一輪不抓（例如按鈕更新正在跑） */
    suspend operator fun invoke(skip: () -> Boolean = { false }): Nothing {
        while (true) {
            val trading = FuturesTradingSession.isTrading(clock.now().toLocalDateTime(TAIPEI))
            delay(if (trading) POLL_INTERVAL_MS else IDLE_CHECK_MS)
            if (trading && !skip()) {
                try {
                    refreshFuturesIntraday()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // 下一輪再試；按鈕更新會顯示原因
                }
            }
        }
    }

    private companion object {
        val TAIPEI = TimeZone.of("Asia/Taipei")
        const val POLL_INTERVAL_MS = 60_000L
        const val IDLE_CHECK_MS = 5 * 60_000L
    }
}
