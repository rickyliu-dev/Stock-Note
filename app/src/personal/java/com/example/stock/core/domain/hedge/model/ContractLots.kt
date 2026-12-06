package com.example.stock.core.domain.hedge.model

/**
 * 某個契約合計的口數與名目（雜項 20：列出「別的契約的多單」用）。
 *
 * @param notional 名目合計（元）；有部位算不出名目時只加總算得出來的
 */
data class ContractLots(
    val contractCode: String,
    val lots: Long,
    val notional: Long
)
