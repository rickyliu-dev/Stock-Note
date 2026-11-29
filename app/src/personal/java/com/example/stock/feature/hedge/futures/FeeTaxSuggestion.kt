package com.example.stock.feature.hedge.futures

import com.example.stock.core.domain.hedge.calc.FuturesFeeCalculator
import com.example.stock.core.domain.hedge.calc.Times100Parser
import com.example.stock.core.domain.hedge.model.FuturesContractSpec

/**
 * 依對話框目前輸入的口數與價格，算出手續費與期交稅的建議值（卡 31）。
 * 口數或價格還不是合法數字、找不到契約設定時，該項是 null（不帶入）。
 */
data class FeeTaxSuggestion(val fee: Long?, val tax: Long?) {
    val total: Long? get() = if (fee != null && tax != null) fee + tax else null

    companion object {
        fun of(spec: FuturesContractSpec?, lotsText: String, priceText: String): FeeTaxSuggestion {
            if (spec == null) return FeeTaxSuggestion(null, null)
            val lots = lotsText.trim().replace(",", "").toLongOrNull()?.takeIf { it > 0L }
                ?: return FeeTaxSuggestion(null, null)
            val price = Times100Parser.parse(priceText)?.takeIf { it > 0L }
            return FeeTaxSuggestion(
                fee = FuturesFeeCalculator.fee(lots, spec),
                tax = price?.let { FuturesFeeCalculator.tax(it, lots, spec) }
            )
        }
    }
}
