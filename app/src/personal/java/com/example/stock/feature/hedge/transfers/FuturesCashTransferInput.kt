package com.example.stock.feature.hedge.transfers

import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.feature.hedge.common.HedgeInputParser

/** 期貨出入金對話框的輸入轉換（卡 56），週檢視頁與出入金頁共用 */
object FuturesCashTransferInput {

    fun amount(text: String): Long = HedgeInputParser.wholeNumber(text, "金額")

    fun account(accountId: Long?): Long = accountId ?: throw HedgeInputException("請選擇現金帳戶")
}
