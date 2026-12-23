package com.example.stock.feature.hedge.futures

import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.feature.hedge.common.HedgeFormat
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/**
 * 新增／編輯部位對話框的輸入內容（數字欄位還是文字，送出時才轉換與驗證）。
 *
 * @param editingId 編輯中的部位 id；null 代表新增
 * @param isClosed 編輯的是已平倉的部位（對話框多顯示出場欄位）
 * @param openFee 進場手續費。新增時依契約設定自動帶入（卡 31）；編輯既有部位時放的是「手續費＋稅」合計
 * @param openTax 進場期交稅，只有新增時使用；存的時候和 [openFee] 加總成 openFeeAndTax
 * @param dividendText 除息調整（元）；空的當作 0
 * @param dividendPerShareText 每股配息，只用來幫忙算 [dividendText]，不存
 */
@Serializable
data class FuturesPositionForm(
    val editingId: Long? = null,
    val contractCode: String,
    val contractMonth: String,
    val side: FuturesSide = FuturesSide.SHORT,
    val lotsText: String = "",
    val openDate: LocalDate,
    val openPriceText: String = "",
    val openFee: FeeTaxField = FeeTaxField(),
    val openTax: FeeTaxField = FeeTaxField(),
    val note: String = "",
    val isClosed: Boolean = false,
    val closeDate: LocalDate? = null,
    val closePriceText: String = "",
    val closeFeeText: String = "",
    val dividendText: String = "",
    val dividendPerShareText: String = ""
) {
    val isNew: Boolean get() = editingId == null

    companion object {
        /** 把既有的部位帶進對話框 */
        fun from(position: FuturesPosition) = FuturesPositionForm(
            editingId = position.id,
            contractCode = position.contractCode,
            contractMonth = position.contractMonth,
            side = position.side,
            lotsText = position.lots.toString(),
            openDate = position.openDate,
            openPriceText = HedgeFormat.price(position.openPriceTimes100).replace(",", ""),
            openFee = FeeTaxField(position.openFeeAndTax.toString(), edited = true),
            note = position.note,
            isClosed = !position.isOpen,
            closeDate = position.closeDate,
            closePriceText = position.closePriceTimes100
                ?.let { HedgeFormat.price(it).replace(",", "") }.orEmpty(),
            closeFeeText = position.closeFeeAndTax?.toString().orEmpty(),
            dividendText = position.dividendAdjustment.takeIf { it != 0L }?.toString().orEmpty()
        )
    }
}
