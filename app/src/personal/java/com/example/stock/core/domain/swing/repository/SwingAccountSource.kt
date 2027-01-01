package com.example.stock.core.domain.swing.repository

import com.example.stock.core.domain.swing.model.SwingAccount
import com.example.stock.core.domain.swing.model.SwingAccountOpening
import com.example.stock.core.domain.swing.model.SwingAccountValues
import com.example.stock.core.domain.swing.model.SwingCashFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/**
 * 季結算向核心取資料、寫出金的介面（卡 41）。實作在 core/data/swing，包住核心既有的 Repository。
 * 不共用避險的 SpotHoldingsSource，讓 swing 與 hedge 兩個 package 互不依賴。
 */
interface SwingAccountSource {

    fun observeAccounts(): Flow<List<SwingAccount>>

    /** 帳戶所有的入金與出金（「調整」、股息、買賣不算） */
    fun observeCashFlows(accountId: Long): Flow<List<SwingCashFlow>>

    /** 目前的現金、持股市值與預估賣出成本（用核心的報價，沒有報價時是平均成本）；帳戶不存在時為 null */
    fun observeCurrentValues(accountId: Long): Flow<SwingAccountValues?>

    /** 帳戶從哪天、用多少錢開始；還沒有任何交易時為 null */
    fun observeOpening(accountId: Long): Flow<SwingAccountOpening?>

    /** 某日（含）以前最近一筆資產快照的現金與市值，不算賣出成本（[SwingAccountValues.sellCost] 是 0）；沒有快照時為 null */
    suspend fun snapshotOnOrBefore(accountId: Long, date: LocalDate): SwingAccountValues?

    /** 同 [snapshotOnOrBefore]，再照快照那天的持股和收盤價算出預估賣出成本；沒有快照時為 null */
    suspend fun valuesOnOrBefore(accountId: Long, date: LocalDate): SwingAccountValues?

    /** 0050 在某日（含）以前最近一筆收盤（×100）；查不到或網路錯誤時為 null */
    suspend fun benchmarkCloseOnOrBefore(date: LocalDate): Long?

    /** 在核心新增一筆出金，回傳交易 id */
    suspend fun addWithdrawal(accountId: Long, date: LocalDate, amount: Long, note: String): Long

    suspend fun deleteTransaction(transactionId: Long)
}
