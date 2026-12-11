package com.example.stock.core.domain.hedge.model

import java.math.BigDecimal

/**
 * 備用金池的參考值（架構 6.9，卡 29；說明書 v0.6 第六節）。純記錄＋參考，建議文字只是參考。金額單位都是元。
 *
 * 卡 54：拿掉「補回維持率基準」（改由維持率區的參考動作 [MaintenanceAction] 取代，低於下限才補）。
 *
 * 總池 = 期貨權益 ＋ 現金合計；T = 避險基礎 × 比例（卡 53）；差額 = 總池 − T。
 *
 * @param cashTotal 參與避險的現金帳戶現金合計
 * @param equity 期貨權益（最新維持率紀錄；沒有紀錄時 0）
 * @param originalMarginTotal 原始保證金合計（最新維持率紀錄；沒有紀錄時 0）
 * @param withdrawable 期貨帳戶可出金金額（6.7）
 * @param baseValue 避險基礎（T 用它算；沒有勾選避險標的時 0）
 * @param pool 總池
 * @param reserveTarget 目標值 T = 避險基礎 × reserveTargetBp ÷ 10000
 * @param achievementRate 達成率 = 總池 ÷ T（比例）；T = 0 時 null
 * @param difference 差額 = 總池 − T（可以是負數）
 * @param buyFromCash 差額 > 0 時，可買現貨中先用現金帳戶的部分 = min(差額, 現金合計)
 * @param buyFromWithdraw 差額 > 0 時，不夠的部分從期貨出金 = 差額 − [buyFromCash]
 * @param gap 差額 < 0 時的缺口 = T − 總池；否則 0
 * @param sellReference 有缺口時可賣 sellSymbol 補現金的參考 = min(賣出上限, 缺口)
 * @param distanceToFloor 距維持率下限的漲幅（估）= (權益 − 原始保證金 × 下限%) ÷ 淨空單名目；沒有紀錄或沒有空單時 null
 * @param hasMarginRecord 有沒有維持率紀錄；沒有時不給建議文字（T 照算）
 * @param hasCashAccount 有沒有勾選任何現金帳戶
 * @param addShort 建議要加空時的資金參考；不用加空時 null
 */
data class ReservePool(
    val cashTotal: Long,
    val equity: Long,
    val originalMarginTotal: Long,
    val withdrawable: Long,
    val baseValue: Long,
    val pool: Long,
    val reserveTarget: Long,
    val achievementRate: BigDecimal?,
    val difference: Long,
    val buyFromCash: Long,
    val buyFromWithdraw: Long,
    val gap: Long,
    val sellReference: Long,
    val distanceToFloor: BigDecimal?,
    val hasMarginRecord: Boolean,
    val hasCashAccount: Boolean,
    val addShort: AddShortFunding?
) {
    /** 有沒有勾選避險標的（避險基礎 > 0）；沒有時 T = 0、不給建議文字 */
    val hasBaseValue: Boolean get() = baseValue > 0L

    /** 已達 T：總池 ≥ T（整數比較；卡 55 選賣出比例用） */
    val reachedTarget: Boolean get() = pool >= reserveTarget

    /** 給不給建議文字：要有維持率紀錄，也要有勾選避險標的 */
    val hasAdvice: Boolean get() = hasMarginRecord && hasBaseValue

    /** 可買現貨金額 = 差額 > 0 時的差額 */
    val buyable: Long get() = maxOf(0L, difference)

    /** 從期貨出金的部分超過可出金金額：出金後會低於維持率基準 */
    val withdrawExceedsBase: Boolean get() = buyFromWithdraw > withdrawable
}
