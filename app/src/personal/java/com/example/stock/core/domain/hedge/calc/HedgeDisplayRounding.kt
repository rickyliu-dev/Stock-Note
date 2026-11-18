package com.example.stock.core.domain.hedge.calc

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 顯示與儲存用的四捨五入。區間、檢查點、維持率的判斷都不經過這裡。
 */
object HedgeDisplayRounding {

    /** 比例（0.19158）轉成百分比並四捨五入：預設到小數一位（19.2） */
    fun ratioToPercent(ratio: BigDecimal, decimals: Int = 1): BigDecimal =
        ratio.movePointRight(2).setScale(decimals, RoundingMode.HALF_UP)

    /** 比例（0.19158）轉成 bp 整數（1916），寫入紀錄與快照時用 */
    fun ratioToBp(ratio: BigDecimal): Long =
        ratio.movePointRight(4).setScale(0, RoundingMode.HALF_UP).toLong()
}
