package com.example.stock.core.data.swing

import com.example.stock.core.domain.stockmove.StockMoveHook
import com.example.stock.core.domain.stockmove.StockMoveNotice
import com.example.stock.core.domain.stockmove.StockMovePlan
import com.example.stock.core.domain.swing.calc.SwingDueCalculator
import com.example.stock.core.domain.swing.repository.SwingAccountSource
import com.example.stock.core.domain.swing.repository.SwingClock
import com.example.stock.core.domain.swing.repository.SwingRepository
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToLong
import kotlinx.coroutines.flow.first

/**
 * 移動的股票牽涉到波段帳戶時，確認視窗要說的話（2026-12-30）：
 * 季結算怎麼算這次移動；上一季還沒結算時請先結算，免得之後重算走勢，季末的庫存就少了（或多了）這檔。
 */
class SwingStockMoveHook @Inject constructor(
    private val repository: SwingRepository,
    private val accountSource: SwingAccountSource,
    private val clock: SwingClock
) : StockMoveHook {

    override suspend fun noticesBefore(plan: StockMovePlan): List<StockMoveNotice> {
        val swingId = repository.observeSettings().first().swingAccountId
        val isOut = plan.source.id == swingId
        if (plan.stocks.isEmpty() || (!isOut && plan.target.id != swingId)) return emptyList()

        val due = SwingDueCalculator.dueQuarters(
            accountId = if (isOut) plan.source.id else plan.target.id,
            settlements = repository.observeSettlements().first(),
            opening = accountSource.observeOpening(if (isOut) plan.source.id else plan.target.id).first(),
            today = clock.today()
        )
        return buildList {
            if (due.isNotEmpty()) {
                add(StockMoveNotice("${due.joinToString("、")} 還沒結算。建議先到波段頁結算再移動，不然季末的庫存可能會算錯。", isWarning = true))
            }
            val value = plan.stocks.sumOf { if (isOut) it.valueOut else it.valueIn }.roundToLong()
            if (value > 0L) {
                val money = String.format(Locale.US, "%,d", value)
                add(StockMoveNotice("波段季結算會照現在的市值 $money 元，先扣賣出手續費和稅，當成今天${if (isOut) "移出" else "移入"}的資金，不算賺賠。"))
            }
        }
    }
}
