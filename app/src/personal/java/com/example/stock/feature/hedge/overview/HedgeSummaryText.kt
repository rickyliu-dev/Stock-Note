package com.example.stock.feature.hedge.overview

import com.example.stock.core.domain.hedge.calc.OptionIndexDistanceCalculator
import com.example.stock.core.domain.hedge.model.CheckpointStatus
import com.example.stock.core.domain.hedge.model.HedgeBandStatus
import com.example.stock.core.domain.hedge.model.HedgeOverview
import com.example.stock.core.domain.hedge.model.MaintenanceAction
import com.example.stock.core.domain.hedge.model.OptionBudgetStatus
import com.example.stock.core.domain.hedge.model.OptionIndexZone
import com.example.stock.core.domain.hedge.model.OptionRentOverview
import com.example.stock.core.domain.hedge.model.ReservePool
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.history.label
import com.example.stock.feature.hedge.margin.ratioText
import com.example.stock.feature.hedge.options.OptionLegNames
import java.math.BigDecimal

/** 摘要卡數字的語氣：畫面依這個上色。狀態色固定，不跟主題換（只有 ACCENT 用主題主色） */
enum class SummaryTone { NORMAL, GOOD, WARN, ERROR, INFO, ACCENT }

/**
 * 一張摘要卡的文字（避險頁改版設計稿）：標題、重點數字、一行補充。
 *
 * @param emphasizeSmall 重點數字較長（例如「已到（結算）」）時用小一號的字
 * @param extra 補充下面再多一行（備用金池的可買回）；沒有是 null
 */
data class SummaryCardText(
    val label: String,
    val value: String,
    val sub: String,
    val tone: SummaryTone = SummaryTone.NORMAL,
    val emphasizeSmall: Boolean = false,
    val extra: String? = null,
    val extraTone: SummaryTone = SummaryTone.NORMAL
)

/**
 * 避險頁上方摘要卡的文字（避險頁改版，2026-12-14 設計稿）。
 * 只挑原本各區塊的重點數字，計算一律沿用 HedgeOverview／OptionRentOverview，這裡不重算。
 */
object HedgeSummaryText {

    /** 維持率：數字＋一句狀態 */
    fun maintenance(overview: HedgeOverview): SummaryCardText {
        val maintenance = overview.maintenance
        if (overview.latestMargin == null || maintenance == null) {
            return SummaryCardText("維持率", "未輸入", "每週輸入一次")
        }
        return when (val action = overview.maintenanceAction) {
            null -> SummaryCardText("維持率", maintenance.ratioText(), "沒有部位")
            MaintenanceAction.Hold -> SummaryCardText("維持率", maintenance.ratioText(), "正常，不動", SummaryTone.GOOD)
            is MaintenanceAction.Withdraw ->
                SummaryCardText("維持率", maintenance.ratioText(), "可出金 ${HedgeFormat.money(action.amount)}", SummaryTone.INFO)
            is MaintenanceAction.TopUp ->
                SummaryCardText("維持率", maintenance.ratioText(), "低於 ${overview.rules.maintenanceFloorPct}%，要補", SummaryTone.ERROR)
        }
    }

    /** 避險比例：比例＋區間狀態；到檢查點且有候選組合時帶第一個組合 */
    fun ratio(overview: HedgeOverview): SummaryCardText {
        val status = overview.ratio.status
        val value = overview.ratio.ratio?.let { HedgeFormat.percent(it) } ?: "—"
        val tone = when (status) {
            HedgeBandStatus.IN_BAND -> SummaryTone.GOOD
            HedgeBandStatus.BELOW, HedgeBandStatus.ABOVE, HedgeBandStatus.NO_SHORT -> SummaryTone.WARN
            HedgeBandStatus.NO_BASE -> SummaryTone.NORMAL
        }
        val band = when (status) {
            HedgeBandStatus.NO_BASE -> "沒有勾選避險標的"
            HedgeBandStatus.NO_SHORT -> "無空單"
            HedgeBandStatus.BELOW -> "低於區間"
            HedgeBandStatus.IN_BAND -> "區間內"
            HedgeBandStatus.ABOVE -> "高於區間"
        }
        val outOfBand = status == HedgeBandStatus.BELOW || status == HedgeBandStatus.ABOVE || status == HedgeBandStatus.NO_SHORT
        val combo = overview.combos.firstOrNull()
        val sub = when {
            !outOfBand -> band
            overview.checkpoint.status !is CheckpointStatus.Reached -> "$band，未到檢查點"
            combo != null -> "$band，建議" + combo.legs.joinToString("、") { leg ->
                if (leg.lotsChange > 0) "加空 ${leg.contractCode} ${leg.lotsChange} 口" else "減空 ${leg.contractCode} ${-leg.lotsChange} 口"
            }
            else -> band
        }
        return SummaryCardText("避險比例", value, sub, tone)
    }

    /** 檢查點：到了沒有＋下次結算日 */
    fun checkpoint(overview: HedgeOverview): SummaryCardText {
        val checkpoint = overview.checkpoint
        val (value, tone) = when (val status = checkpoint.status) {
            CheckpointStatus.NoBaseline -> "尚未建立基準" to SummaryTone.NORMAL
            CheckpointStatus.NotReached -> "未到" to SummaryTone.NORMAL
            is CheckpointStatus.Reached -> "已到（${status.reason.label()}）" to SummaryTone.ACCENT
        }
        val date = checkpoint.nextSettlementDate
        val days = checkpoint.daysToSettlement
        val sub = if (date != null && days != null) {
            "下次 ${date.monthNumber}/${date.dayOfMonth}，" + if (days == 0) "今天" else "剩 $days 天"
        } else {
            "沒有未平倉的契約"
        }
        return SummaryCardText("檢查點", value, sub, tone, emphasizeSmall = true)
    }

    /** 備用金池：總池＋達成率，下面一行是可買回（2026-12-30） */
    fun reservePool(overview: HedgeOverview): SummaryCardText {
        val pool = overview.reservePool ?: return SummaryCardText("備用金池", "—", "還算不出來", emphasizeSmall = true)
        val rate = pool.achievementRate?.let { HedgeFormat.percent(it, decimals = 2) } ?: "—"
        val (extra, tone) = buyableLine(pool)
        return SummaryCardText(
            "備用金池", HedgeFormat.money(pool.pool), "達成率 $rate", emphasizeSmall = true, extra = extra, extraTone = tone
        )
    }

    /** 卡片只有半個螢幕寬，每種情況都壓在一行左右；只有維持率不夠時會折成兩行 */
    private fun buyableLine(pool: ReservePool): Pair<String, SummaryTone> = when {
        !pool.hasMarginRecord -> "可買回 —，先輸入維持率" to SummaryTone.NORMAL
        !pool.hasBaseValue -> "可買回 —，先勾避險標的" to SummaryTone.NORMAL
        pool.gap > 0L -> "可買回 0，還差 ${HedgeFormat.money(pool.gap)}" to SummaryTone.NORMAL
        pool.withdrawExceedsBase ->
            "可買回 ${HedgeFormat.money(pool.buyable)}，先顧維持率，最多拿 ${HedgeFormat.money(pool.buyableNow)}" to SummaryTone.WARN
        pool.buyable > 0L -> "可買回 ${HedgeFormat.money(pool.buyable)}" to SummaryTone.GOOD
        pool.difference > 0L -> "可買回 0，先留給可花" to SummaryTone.NORMAL
        else -> "可買回 0，剛好達標" to SummaryTone.NORMAL
    }

    /**
     * 持有部位（2026-12-15 改）：最大獲利與虧損都已鎖定，剩下只看指數走到哪，
     * 所以重點數字是「最需要注意的那組離 SC 還幾點」，補充幾組與最近結算日；最大虧損合計放詳細頁。
     */
    fun optionPositions(overview: OptionRentOverview, index: BigDecimal?): SummaryCardText {
        val spreads = overview.openRows.map { it.spread }
        if (spreads.isEmpty()) return SummaryCardText("持有部位", "0 組", "沒有未平倉的價差")
        val sets = spreads.sumOf { it.sets }
        val expiry = spreads.mapNotNull { it.expiryDate }.minOrNull()
        val sub = "$sets 組，" + if (expiry != null) "最近結算 ${expiry.monthNumber}/${expiry.dayOfMonth}" else "結算日未填"
        val nearest = OptionIndexDistanceCalculator.nearest(spreads, index)
            ?: return SummaryCardText("持有部位", "$sets 組", sub.substringAfter("，") + "，沒有指數", emphasizeSmall = true)
        val (spread, distance) = nearest
        val names = OptionLegNames.of(spread.type)
        return when (distance.zone) {
            OptionIndexZone.SAFE ->
                SummaryCardText("持有部位", "離 ${names.sell} ${distance.toSell} 點", sub, emphasizeSmall = true)
            OptionIndexZone.SELL_TOUCHED ->
                SummaryCardText("持有部位", "碰到 ${names.sell}", "離 ${names.buy} ${distance.toBuy} 點；$sub", SummaryTone.WARN, emphasizeSmall = true)
            OptionIndexZone.BUY_TOUCHED ->
                SummaryCardText("持有部位", "碰到 ${names.buy}", "考慮提前平倉；$sub", SummaryTone.ERROR, emphasizeSmall = true)
        }
    }

    /** 風險預算：已用（未平倉最大虧損合計）／預算，Call、Put 加總 */
    fun optionBudget(overview: OptionRentOverview): SummaryCardText {
        val budget = overview.budget
        val used = budget.call.openMaxLoss + budget.put.openMaxLoss
        val total = budget.call.budget + budget.put.budget
        val over = budget.call.status == OptionBudgetStatus.OVER || budget.put.status == OptionBudgetStatus.OVER
        return SummaryCardText(
            "風險預算",
            "已用 ${HedgeFormat.money(used)}",
            "預算 ${HedgeFormat.money(total)}" + if (over) "，超過" else "",
            if (over) SummaryTone.ERROR else SummaryTone.NORMAL,
            emphasizeSmall = true
        )
    }

    /** 可用資金：可花欠額為主，補充預留金；買回看期貨分頁備用金池的可買回（2026-12-30） */
    fun optionCash(overview: OptionRentOverview): SummaryCardText {
        val allocation = overview.allocation
        return SummaryCardText(
            "可用資金",
            "可花 ${HedgeFormat.money(allocation.spendOwed)}",
            "預留金 ${HedgeFormat.money(allocation.reserved)}",
            if (allocation.spendOwed < 0L) SummaryTone.ERROR else SummaryTone.NORMAL,
            emphasizeSmall = true
        )
    }

    /** 捐款：今年已撥捐款／目標 */
    fun optionDonation(overview: OptionRentOverview): SummaryCardText {
        val donation = overview.allocation.donation
        val done = donation.target > 0L && donation.remaining == 0L
        return SummaryCardText(
            "捐款",
            "${HedgeFormat.money(donation.donated)}／${HedgeFormat.money(donation.target)}",
            "${donation.year} 年已撥" + if (done) "，已達成" else "",
            if (done) SummaryTone.GOOD else SummaryTone.NORMAL,
            emphasizeSmall = true
        )
    }
}
