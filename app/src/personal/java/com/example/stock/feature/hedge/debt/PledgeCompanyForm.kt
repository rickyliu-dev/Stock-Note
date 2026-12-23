package com.example.stock.feature.hedge.debt

import com.example.stock.core.domain.debt.PledgeCompany
import com.example.stock.core.domain.debt.PledgeRatioMode
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeInputParser
import kotlinx.serialization.Serializable

/** 質押公司對話框的欄位（2026-12-23）；[parse] 格式不對丟 HedgeInputException */
@Serializable
data class PledgeCompanyForm(
    val name: String = "",
    val ratioMode: PledgeRatioMode = PledgeRatioMode.COMBINED,
    /** 預設年利率（%），可以留空 */
    val rateText: String = ""
) {
    fun parse(id: Long = 0L): PledgeCompany = PledgeCompany(
        id = id,
        name = name,
        ratioMode = ratioMode,
        defaultRatePpm = if (rateText.isBlank()) null else HedgeInputParser.percentToPpm(rateText, "預設年利率")
    )

    companion object {
        fun from(company: PledgeCompany) = PledgeCompanyForm(
            name = company.name,
            ratioMode = company.ratioMode,
            rateText = company.defaultRateText
        )
    }
}

/** 預設年利率放進輸入欄位的文字；沒填是空字串 */
val PledgeCompany.defaultRateText: String get() = defaultRatePpm?.let(HedgeFormat::ppmAsPercent).orEmpty()
