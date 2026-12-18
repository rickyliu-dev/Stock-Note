package com.example.stock.feature.hedge.debt

import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.debt.DebtType
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeInputParser
import kotlinx.datetime.LocalDate

/** 對話框裡的文字欄位（2026-12-18）。存檔時用 [parse] 轉成 DebtRecord，格式不對丟 HedgeInputException */
data class DebtForm(
    val type: DebtType,
    val name: String = "",
    val principalText: String = "",
    val rateText: String = "",
    val startDate: LocalDate,
    val termText: String = "",
    val paymentText: String = "",
    val symbolText: String = "",
    val sharesText: String = "",
    val note: String = ""
) {
    /** 只讀這個種類用得到的欄位；切換種類時另一種的欄位留著也不影響 */
    fun parse(id: Long = 0L): DebtRecord {
        val isPledge = type == DebtType.PLEDGE
        return DebtRecord(
            id = id,
            type = type,
            name = name,
            principal = HedgeInputParser.wholeNumber(principalText, if (isPledge) "借款金額" else "本金"),
            annualRateBp = HedgeInputParser.percentToBp(rateText, "年利率"),
            startDate = startDate,
            termMonths = if (isPledge) null else optional(termText, "期數")?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt(),
            monthlyPayment = if (isPledge) null else optional(paymentText, "月付金"),
            pledgedSymbol = if (isPledge) symbolText.trim().takeIf { it.isNotEmpty() } else null,
            pledgedShares = if (isPledge) optional(sharesText, "質押股數") else null,
            note = note
        )
    }

    private fun optional(text: String, label: String): Long? =
        if (text.isBlank()) null else HedgeInputParser.wholeNumber(text, label)

    companion object {
        fun empty(type: DebtType, today: LocalDate) = DebtForm(type = type, startDate = today)

        fun from(record: DebtRecord) = DebtForm(
            type = record.type,
            name = record.name,
            principalText = record.principal.toString(),
            rateText = HedgeFormat.bpNumber(record.annualRateBp),
            startDate = record.startDate,
            termText = record.termMonths?.toString().orEmpty(),
            paymentText = record.monthlyPayment?.toString().orEmpty(),
            symbolText = record.pledgedSymbol.orEmpty(),
            sharesText = record.pledgedShares?.toString().orEmpty(),
            note = record.note
        )
    }
}
