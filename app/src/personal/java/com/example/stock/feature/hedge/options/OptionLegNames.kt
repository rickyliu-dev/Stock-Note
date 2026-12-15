package com.example.stock.feature.hedge.options

import com.example.stock.core.domain.hedge.model.OptionSpreadType

/** 價差兩腳的簡稱：Bear Call 是 SC（賣方）／BC（買方），Bull Put 是 SP／BP */
data class OptionLegNames(val sell: String, val buy: String) {
    companion object {
        fun of(type: OptionSpreadType): OptionLegNames = when (type) {
            OptionSpreadType.CALL -> OptionLegNames("SC", "BC")
            OptionSpreadType.PUT -> OptionLegNames("SP", "BP")
        }
    }
}
