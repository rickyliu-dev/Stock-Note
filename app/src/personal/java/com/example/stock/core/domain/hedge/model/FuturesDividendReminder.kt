package com.example.stock.core.domain.hedge.model

import com.example.stock.core.domain.dividend.model.DividendReminderKind
import com.example.stock.core.domain.dividend.model.ExDividendEvent
import kotlinx.datetime.LocalDate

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
 * 一則期貨部位的除息提醒（只有 Pro 的避險頁）。現貨的快除息、記股息在核心（首頁），Basic 也有。
 *
 * @param futures UPCOMING 是未平倉的部位；RECORD 是跨過除息日但還沒填除息扣款的
 */
data class FuturesDividendReminder(
    val kind: DividendReminderKind,
    val event: ExDividendEvent,
    val futures: List<DividendFuturesImpact>
) {
    /** 按「不用再提醒」時記下的 key；和現貨的提醒分開記 */
    val key: String get() = keyOf(kind, event.code, event.exDate)

    companion object {
        /** 例如 FUTURES_UPCOMING:0050:2026-12-18；最後一段是除息日，清舊 key 時用 */
        fun keyOf(kind: DividendReminderKind, code: String, exDate: LocalDate): String =
            "FUTURES_${kind.name}:$code:$exDate"
    }
}
