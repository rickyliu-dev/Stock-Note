package com.example.stock.core.domain.dividend.model

import java.math.BigDecimal
import kotlinx.datetime.LocalDate

/**
 * 一筆除息預告（配息提醒，2026-12-15）。資料來源：臺灣證券交易所除權除息預告表。
 *
 * @param code 證券代號，不帶 .TW 這類後綴，例如 0050
 * @param cashDividend 每股（每單位）現金股利，例如 0.6
 */
data class ExDividendEvent(
    val code: String,
    val name: String,
    val exDate: LocalDate,
    val cashDividend: BigDecimal
)
