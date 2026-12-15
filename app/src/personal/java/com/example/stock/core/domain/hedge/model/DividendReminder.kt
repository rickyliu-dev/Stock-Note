package com.example.stock.core.domain.hedge.model

import java.math.BigDecimal
import kotlinx.datetime.LocalDate

/** 配息提醒的種類（2026-12-15） */
enum class DividendReminderKind {
    /** 快除息了：除息日在今天到之後幾天內 */
    UPCOMING,

    /** 已除息：記得在發放後記現金股息；期貨部位還沒填除息扣款也提醒 */
    RECORD
}

/**
 * 期貨部位受這次除息影響的部分：股票期貨（例如 SRF 對 0050）跨過除息日時，
 * 期交所會從空方權益數扣「配息 × 乘數 × 口數」、加給多方。
 *
 * @param amount 這幾口的除息金額（元）
 */
data class DividendFuturesImpact(
    val contractCode: String,
    val side: FuturesSide,
    val lots: Long,
    val amount: Long
)

/**
 * 一則配息提醒。
 *
 * @param shares 現貨持股（所有新台幣帳戶加總，股）；只有期貨部位、沒有現貨時是 0
 * @param estimatedCash 預估領到的現金股息（元）= 持股 × 每股配息，四捨五入
 * @param futures 受影響的期貨部位；UPCOMING 是未平倉的，RECORD 是跨過除息日但還沒填除息扣款的
 */
data class DividendReminder(
    val kind: DividendReminderKind,
    val event: ExDividendEvent,
    val shares: BigDecimal,
    val estimatedCash: Long,
    val futures: List<DividendFuturesImpact>
) {
    /** 按「不用再提醒」時記下的 key；同一檔同一次除息的兩種提醒分開記 */
    val key: String get() = keyOf(kind, event.code, event.exDate)

    companion object {
        fun keyOf(kind: DividendReminderKind, code: String, exDate: LocalDate): String = "${kind.name}:$code:$exDate"
    }
}
