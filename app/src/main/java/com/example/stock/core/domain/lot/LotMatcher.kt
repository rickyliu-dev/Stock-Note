package com.example.stock.core.domain.lot

import com.example.stock.core.domain.model.CostBasisMethod

/**
 * 賣出時決定沖銷哪幾筆買入
 * consume 會直接修改 lots，回傳被沖銷掉的成本
 */
interface LotMatcher {
    fun consume(lots: MutableList<OpenLot>, sharesToSell: Double): Double

    companion object {
        fun of(method: CostBasisMethod): LotMatcher = when (method) {
            CostBasisMethod.AVERAGE_COST -> AverageCostLotMatcher
            CostBasisMethod.FIFO -> FifoLotMatcher
            CostBasisMethod.LIFO -> LifoLotMatcher
        }
    }
}

/** 先進先出：從最早的買入開始扣 */
object FifoLotMatcher : LotMatcher {
    override fun consume(lots: MutableList<OpenLot>, sharesToSell: Double): Double =
        consumeInOrder(lots, sharesToSell, fromFront = true)
}

/** 後進先出：從最近的買入開始扣 */
object LifoLotMatcher : LotMatcher {
    override fun consume(lots: MutableList<OpenLot>, sharesToSell: Double): Double =
        consumeInOrder(lots, sharesToSell, fromFront = false)
}

/** 平均成本：每一筆按持股比例一起扣，每筆的每股成本不變 */
object AverageCostLotMatcher : LotMatcher {
    override fun consume(lots: MutableList<OpenLot>, sharesToSell: Double): Double {
        val totalShares = lots.sumOf { it.shares }
        if (sharesToSell <= 0.0 || totalShares <= 0.0) return 0.0
        if (sharesToSell >= totalShares - EPSILON) {
            val cost = lots.sumOf { it.cost }
            lots.clear()
            return cost
        }
        val keepRatio = 1.0 - sharesToSell / totalShares
        var cost = 0.0
        for (i in lots.indices) {
            val lot = lots[i]
            val keptShares = lot.shares * keepRatio
            cost += (lot.shares - keptShares) * lot.unitCost
            lots[i] = lot.copy(shares = keptShares)
        }
        lots.removeAll { it.shares <= EPSILON }
        return cost
    }
}

/**
 * 先進先出＋現沖：先扣同一天的買入（現股當沖，同一天買賣的相同數量互相抵銷），
 * 剩下的再從最早的買入開始扣
 * @param isSameDay 這筆買入是不是跟賣出同一天
 */
fun consumeDayTradeFirst(
    lots: MutableList<OpenLot>,
    sharesToSell: Double,
    isSameDay: (OpenLot) -> Boolean
): Double {
    if (sharesToSell <= 0.0 || lots.isEmpty()) return 0.0
    val sameDay = lots.filter(isSameDay).toMutableList()
    val earlier = lots.filterNot(isSameDay).toMutableList()
    val sameDaySharesBefore = sameDay.sumOf { it.shares }
    var cost = consumeInOrder(sameDay, sharesToSell, fromFront = true)
    val dayTradeShares = sameDaySharesBefore - sameDay.sumOf { it.shares }
    cost += consumeInOrder(earlier, sharesToSell - dayTradeShares, fromFront = true)
    // 依原本的買入順序放回去
    val remaining = (earlier + sameDay).associateBy { it.buyId }
    val order = lots.map { it.buyId }
    lots.clear()
    order.forEach { id -> remaining[id]?.let { lots.add(it) } }
    return cost
}

private const val EPSILON = 1e-9

private fun consumeInOrder(lots: MutableList<OpenLot>, sharesToSell: Double, fromFront: Boolean): Double {
    var consumed = 0.0
    var cost = 0.0
    while (consumed < sharesToSell && lots.isNotEmpty()) {
        val index = if (fromFront) 0 else lots.lastIndex
        val lot = lots[index]
        val take = minOf(sharesToSell - consumed, lot.shares)
        cost += take * lot.unitCost
        consumed += take
        if (take >= lot.shares) lots.removeAt(index)
        else lots[index] = lot.copy(shares = lot.shares - take)
    }
    return cost
}
