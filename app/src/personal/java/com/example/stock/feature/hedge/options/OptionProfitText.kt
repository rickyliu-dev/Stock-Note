package com.example.stock.feature.hedge.options

import com.example.stock.core.domain.hedge.model.OptionSpreadFigures
import com.example.stock.feature.hedge.common.HedgeFormat

/** 最大獲利的顯示文字（2026-12-30）：每個地方都標明有沒有扣手續費和稅 */
object OptionProfitText {

    /** 沒有兩腳點數的舊紀錄標「沒扣」 */
    fun label(figures: OptionSpreadFigures): String =
        if (figures.openCost == null) "最大獲利（沒扣手續費和稅）" else "最大獲利（已扣手續費和稅）"

    /** 一行的寫法：最大獲利 723（已扣手續費 24、稅 3） */
    fun line(figures: OptionSpreadFigures): String {
        val profit = "最大獲利 ${HedgeFormat.money(figures.maxProfit)}"
        val cost = figures.openCost ?: return "$profit（沒扣手續費和稅）"
        return "$profit（已扣手續費 ${HedgeFormat.money(cost.fee)}、稅 ${HedgeFormat.money(cost.tax)}）"
    }
}
