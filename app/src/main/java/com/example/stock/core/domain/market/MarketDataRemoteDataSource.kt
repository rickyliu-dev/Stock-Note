package com.example.stock.core.domain.market

import kotlinx.datetime.LocalDate

/**
 * 讀後端的台股盤後資料（格式見 docs/市場資料後端規格.md，schema v1）。
 * 檔案不存在（HTTP 404：非交易日、2020 年以前、當天還沒產生）回傳 null；其他錯誤丟例外，休市和壞掉不會混在一起。
 */
interface MarketDataRemoteDataSource {
    suspend fun meta(): MarketMeta?
    suspend fun tradingDays(year: Int): List<LocalDate>?
    suspend fun symbols(): Map<String, MarketSymbol>?
    suspend fun close(date: LocalDate): DailyCloseTable?
    suspend fun exright(year: Int): List<ExRight>?
    suspend fun exrightUpcoming(): List<ExRight>?
}
