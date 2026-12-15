package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.SpotAccount
import com.example.stock.core.domain.hedge.model.SpotDividendRecord
import com.example.stock.core.domain.hedge.model.SpotHolding
import com.example.stock.core.domain.hedge.model.SpotTrade
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * 向核心取現貨資料的介面。避險這邊一律經過它，不直接碰核心的 Repository，
 * 測試時可以替換成假資料。實作在 core/data/hedge，包住核心既有的 UseCase／Repository。
 */
interface SpotHoldingsSource {

    /** 核心的所有帳戶 */
    fun observeAccounts(): Flow<List<SpotAccount>>

    /** 所有帳戶目前的持股（股數 > 0），不含現金 */
    fun observeHoldings(): Flow<List<SpotHolding>>

    /**
     * 各帳戶的現金餘額（帳戶 id → 帳戶幣別的金額），只有開現金管理的帳戶；算法與核心首頁相同（卡 29）。
     * 沒有任何交易的帳戶就是初始餘額。
     */
    fun observeCashBalances(): Flow<Map<Long, BigDecimal>>

    /** 現貨報價（代號 → 現價），只有核心已經抓過報價的代號；SRF 用 0050 概估時讀這裡 */
    fun observeQuotePrices(): Flow<Map<String, BigDecimal>>

    /**
     * 所有帳戶的現貨買進、賣出、減資（卡 55，算檢查點的期間買賣）。
     * 金額和核心算現金餘額的公式相同；現金股息、股票股利、分割、入金、出金、調整不列。
     */
    fun observeTrades(): Flow<List<SpotTrade>>

    /**
     * 所有帳戶記過的現金股息（配息提醒，2026-12-15）。預設是空的，測試用的假資料不用跟著改。
     */
    fun observeDividendRecords(): Flow<List<SpotDividendRecord>> = flowOf(emptyList())
}
