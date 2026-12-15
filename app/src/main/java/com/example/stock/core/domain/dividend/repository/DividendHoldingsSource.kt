package com.example.stock.core.domain.dividend.repository

import com.example.stock.core.domain.dividend.model.DividendHolding
import com.example.stock.core.domain.dividend.model.DividendRecord
import kotlinx.coroutines.flow.Flow

/** 現貨配息提醒向核心取持股和記過的股息。實作包住核心的交易紀錄，測試時可以換成假資料。 */
interface DividendHoldingsSource {

    /** 所有新台幣帳戶目前的持股，同一檔加總；股數 > 0 的才列 */
    fun observeHoldings(): Flow<List<DividendHolding>>

    /** 所有帳戶記過的現金股息 */
    fun observeDividendRecords(): Flow<List<DividendRecord>>
}
