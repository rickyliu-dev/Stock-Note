package com.example.stock.core.domain.swing.model

import kotlinx.datetime.LocalDate

/**
 * 一個帳戶是從什麼時候、用多少錢開始的（2026-12-30）：換新的波段帳戶時，第一季從這裡算起。
 *
 * @param date 第一筆交易（含入金）的日期
 * @param capital 開始時就有的錢，不含入金：初始餘額，加上同一季第一筆現金紀錄用「調整」直接設定的金額。
 *   用「入金」記的錢算在當季新投入資金 C，這裡不算，才不會算兩次
 */
data class SwingAccountOpening(
    val date: LocalDate,
    val capital: Long
)
