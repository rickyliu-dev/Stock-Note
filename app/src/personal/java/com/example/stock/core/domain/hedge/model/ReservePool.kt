package com.example.stock.core.domain.hedge.model

import java.math.BigDecimal

/**
 * 備用金池的參考值（架構 6.9，卡 29；說明書 v0.6 第六節）。純記錄＋參考，建議文字只是參考。金額單位都是元。
 *
 * 卡 54：拿掉「補回維持率基準」（改由維持率區的參考動作 [MaintenanceAction] 取代，低於下限才補）。
 *
 * 總池 = 期貨權益 ＋ 現金合計；T = 避險基礎 × 比例（卡 53）；差額 = 總池 − T；可買回 = 差額 − 還沒花的可花（2026-12-30）。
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
 * @param claims 池子裡已經有用途的收租錢（還沒花的可花、未平倉的預留金）
 * @param buyFromCash [buyable] 裡先用現金帳戶的部分 = min(可買回, 現金合計)
 * @param buyFromWithdraw 不夠的部分從期貨出金 = 可買回 − [buyFromCash]
 * @param safeToTake 補完維持率、留下還沒花的可花之後，現金加期貨可出金還能拿多少；超過就會壓低維持率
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
    val addShort: AddShortFunding?,
    val claims: ReservePoolClaims = ReservePoolClaims.NONE,
    val safeToTake: Long = Long.MAX_VALUE
) {
    /** 有沒有勾選避險標的（避險基礎 > 0）；沒有時 T = 0、不給建議文字 */
    val hasBaseValue: Boolean get() = baseValue > 0L

    /** 已達 T：總池 ≥ T（整數比較；卡 55 選賣出比例用） */
    val reachedTarget: Boolean get() = pool >= reserveTarget

    /** 給不給建議文字：要有維持率紀錄，也要有勾選避險標的 */
    val hasAdvice: Boolean get() = hasMarginRecord && hasBaseValue

    /** 可買回（2026-12-30，取代買回欠額）= 池子溢出的錢 − 還沒花的可花，最少 0 */
    val buyable: Long get() = maxOf(0L, difference - claims.unspent)

    /** 現在就能拿的可買回：維持率優先，超過 [safeToTake] 的先不拿 */
    val buyableNow: Long get() = minOf(buyable, safeToTake)

    /** 全部拿出來會壓低維持率（低於基準，或還沒補回基準） */
    val withdrawExceedsBase: Boolean get() = buyable > safeToTake
}

/**
 * 備用金池裡已經有用途的收租錢（2026-12-30）。取利、租金和現金、期貨是同一個池子，還沒拿出去的都算在總池裡。
 * 捐款從可花出，已經包在 [unspent]；空單取利的獎勵出金時就離開池子，兩個都不另外扣。
 *
 * @param unspent 還沒花的可花（元，≥ 0）= 可花欠額；多花時是 0，不加回池子
 * @param reserved 未平倉那幾組的預留金（元，≥ 0）；只提醒，不從可買回扣
 */
data class ReservePoolClaims(val unspent: Long, val reserved: Long) {
    companion object {
        val NONE = ReservePoolClaims(unspent = 0L, reserved = 0L)
    }
}
