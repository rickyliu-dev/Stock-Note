package com.example.stock.core.domain.swing.model

import kotlinx.datetime.LocalDate

/**
 * 季結算以外償還前季欠帳分紅的一筆紀錄（雜項 28）。
 *
 * 金額直接從「下一次結算的前季欠帳 E」扣掉：日期落在哪一季，就扣那一季結算的 E；
 * 對應的核心出金（[transactionId]）不算進當季新投入資金 C，避免同一筆錢扣兩次。
 *
 * @param accountId 哪個帳戶的欠帳，只扣那個帳戶的 E
 * @param transactionId 核心那筆出金的 id；舊資料或核心那筆被刪掉時仍保留紀錄
 * @param createdCoreWithdrawal true = 出金是 App 幫忙記的，刪除這筆償還時一起刪；false = 連到核心本來就有的出金，不刪
 */
data class SwingDebtRepayment(
    val id: Long,
    val accountId: Long,
    val date: LocalDate,
    val amount: Long,
    val transactionId: Long?,
    val createdCoreWithdrawal: Boolean,
    val note: String = ""
)
