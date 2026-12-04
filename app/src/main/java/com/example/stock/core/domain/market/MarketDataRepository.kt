package com.example.stock.core.domain.market

import kotlinx.datetime.LocalDate

/** 台股盤後收盤：手機快取優先，沒有才讀後端。網路錯誤、格式或 schema 不符時丟例外，不會當成沒有資料 */
interface MarketDataRepository {

    /** 後端最新一天的收盤日期；還沒有資料時是 null */
    suspend fun latestCloseDate(): LocalDate?

    /** 某年的交易日（升冪）；後端沒有那年的檔案（2020 年以前、還沒產生）回傳 null */
    suspend fun tradingDays(year: Int): List<LocalDate>?

    /**
     * 某日的收盤。沒有收盤的代號不在結果裡；那天沒有檔案（非交易日、還沒產生）回傳 null。
     * 結果裡的 [DailyClose.close] 一定有值。
     */
    suspend fun closes(date: LocalDate, symbols: Collection<String>): Map<String, DailyClose>?

    /** 某代號在某日的收盤；沒有就是 null */
    suspend fun close(date: LocalDate, symbol: String): DailyClose?

    /** 某代號在某日以前（含）最近一筆收盤；停牌時往前找，最多找 10 個交易日 */
    suspend fun closeOnOrBefore(date: LocalDate, symbol: String): DailyClose?

    /** 某日快取裡還沒查過的代號，不打網路 */
    suspend fun missingSymbols(date: LocalDate, symbols: Collection<String>): Set<String>
}
