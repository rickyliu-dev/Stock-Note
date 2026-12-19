package com.example.stock.core.domain.alert

import com.example.stock.core.domain.debt.PledgeAlertLevel
import com.example.stock.core.domain.debt.PledgeAlertThresholds

/** 期貨估算維持率現在在哪一段（2026-12-19，維持率通知用） */
enum class HedgeAlertZone {
    /** 低於維持率下限 */
    LOW,

    /** 下限和出金門檻之間 */
    NORMAL,

    /** 達到出金門檻 */
    HIGH
}

/**
 * 維持率通知的判斷（2026-12-19），純計算：
 *
 * - 只在「跨線」時通知一次，停在線外不會一直通知。
 * - 回到線內要多走 [HYSTERESIS_PCT] 個百分點才算真的回來（例如下限 200%，要回到 210% 以上），
 *   避免估算維持率在線附近上下跳時一直通知；真的回來之後再跨線才會再通知。
 * - 第一次檢查（沒有上一次的狀態，例如剛打開通知）已經在線外，也通知一次。
 */
object MaintenanceAlertRules {

    /** 回到線內要多走幾個百分點才算回來 */
    const val HYSTERESIS_PCT = 10.0

    /**
     * 期貨估算維持率在哪一段。
     * 低於 [lowPct]（維持率下限）是 LOW；達到 [highPct]（出金門檻）是 HIGH；其他是 NORMAL，再套用回到線內的緩衝。
     */
    fun hedgeZone(ratioPct: Double, lowPct: Double, highPct: Double, previous: HedgeAlertZone?): HedgeAlertZone {
        val raw = when {
            ratioPct < lowPct -> HedgeAlertZone.LOW
            ratioPct >= highPct -> HedgeAlertZone.HIGH
            else -> HedgeAlertZone.NORMAL
        }
        if (raw != HedgeAlertZone.NORMAL) return raw
        return when (previous) {
            HedgeAlertZone.LOW -> if (ratioPct < lowPct + HYSTERESIS_PCT) HedgeAlertZone.LOW else raw
            HedgeAlertZone.HIGH -> if (ratioPct >= highPct - HYSTERESIS_PCT) HedgeAlertZone.HIGH else raw
            else -> raw
        }
    }

    /** 進到 LOW 或 HIGH、而且上一次不在同一段時才通知 */
    fun shouldNotifyHedge(previous: HedgeAlertZone?, current: HedgeAlertZone): Boolean =
        current != HedgeAlertZone.NORMAL && current != previous

    /**
     * 質押維持率在哪一段（照資產頁設的兩條提醒線：注意、要先補錢）。
     * 變差馬上算；變好時要比上一段的線多 [HYSTERESIS_PCT] 個百分點才算（例如補錢線 160%，回到 170% 才算回到「注意」）。
     */
    fun pledgeLevel(ratioPct: Double, thresholds: PledgeAlertThresholds, previous: PledgeAlertLevel?): PledgeAlertLevel {
        val raw = thresholds.levelOf(ratioPct)
        if (previous == null || raw.ordinal >= previous.ordinal) return raw
        val line = when (previous) {
            PledgeAlertLevel.TOP_UP -> thresholds.topUpPercent
            PledgeAlertLevel.WATCH -> thresholds.watchPercent
            PledgeAlertLevel.OK -> return raw
        }
        return if (ratioPct >= line + HYSTERESIS_PCT) raw else previous
    }

    /** 變差（正常 → 注意 → 要先補錢）才通知；第一次檢查已經不是正常也通知一次 */
    fun shouldNotifyPledge(previous: PledgeAlertLevel?, current: PledgeAlertLevel): Boolean =
        current != PledgeAlertLevel.OK && (previous == null || current.ordinal > previous.ordinal)
}
