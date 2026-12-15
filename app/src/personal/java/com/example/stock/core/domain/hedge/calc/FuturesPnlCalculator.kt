package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesSide
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 期貨損益（避險功能架構 5.4）。損益不存資料庫，用算的。
 *
 * 空單 =（進場價 − 出場價）× 乘數 × 口數；多單方向相反。
 * 跨過除息日的部位再加減除息調整：空單扣掉、多單加回（2026-12-15，跟期貨商對帳單一致）。
 */
object FuturesPnlCalculator {

    /**
     * 已實現損益（元）= 價差損益 − 進出場手續費稅。
     * @return 未平倉（沒有出場價）時回傳 null
     */
    fun realized(position: FuturesPosition, multiplier: Long): Long? {
        val closePrice = position.closePriceTimes100 ?: return null
        val gross = priceDifferenceProfit(position, closePrice, multiplier)
        val fees = position.openFeeAndTax + (position.closeFeeAndTax ?: 0L)
        return gross - fees + dividendEffect(position)
    }

    /**
     * 未實現損益（元），不扣手續費稅，但含除息調整：除息後期貨價格掉了配息、權益數也被扣了，
     * 只看價差會多算。沒遇到除息、現價等於進場價時為 0。
     */
    fun unrealized(position: FuturesPosition, currentPriceTimes100: Long, multiplier: Long): Long =
        priceDifferenceProfit(position, currentPriceTimes100, multiplier) + dividendEffect(position)

    /** 除息調整對損益的影響：空單被扣（負）、多單拿到（正） */
    fun dividendEffect(position: FuturesPosition): Long = when (position.side) {
        FuturesSide.SHORT -> -position.dividendAdjustment
        FuturesSide.LONG -> position.dividendAdjustment
    }

    /**
     * 除息扣款試算：每股配息 × 乘數 × 口數，四捨五入到元。
     * @param dividendPerShare 每股（每單位）配息，例如 0.6
     */
    fun dividendAdjustment(dividendPerShare: BigDecimal, multiplier: Long, lots: Long): Long =
        dividendPerShare
            .multiply(BigDecimal(multiplier))
            .multiply(BigDecimal(lots))
            .setScale(0, RoundingMode.HALF_UP)
            .toLong()

    private fun priceDifferenceProfit(position: FuturesPosition, exitPriceTimes100: Long, multiplier: Long): Long {
        val differenceTimes100 = when (position.side) {
            FuturesSide.SHORT -> position.openPriceTimes100 - exitPriceTimes100
            FuturesSide.LONG -> exitPriceTimes100 - position.openPriceTimes100
        }
        return BigDecimal(differenceTimes100)
            .multiply(BigDecimal(multiplier))
            .multiply(BigDecimal(position.lots))
            .movePointLeft(2)
            .setScale(0, RoundingMode.HALF_UP)
            .toLong()
    }
}
