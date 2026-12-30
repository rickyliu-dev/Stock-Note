package com.example.stock.feature.hedge.overview

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.example.stock.core.domain.hedge.calc.ReservePoolCalculator
import com.example.stock.core.domain.hedge.model.AddShortFunding
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.ReservePool
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeSectionCard

/**
 * 週檢視頁的「備用金池」區（卡 29，架構 6.9、第八節）：一直顯示。
 * 定位是純記錄＋參考值，建議文字前面都標「參考」，做不做由使用者決定。
 * 2026-12-30（Ricky）：加「可買回」取代選擇權那邊的買回欠額：池子超過目標、再扣掉還沒花的可花，才拿去買現貨。
 * 要加空時，同一區下方多一段「加空資金」。
 */
@Composable
fun ReservePoolSection(
    pool: ReservePool,
    rules: HedgeRules,
    referenceContractCode: String? = null,
    rewardBalance: Long = 0L,
    onOpenCashAccounts: () -> Unit
) {
    HedgeSectionCard(title = "備用金池", info = FuturesFormulaText.reservePool(pool, rules)) {
        HedgeLabelValue("現金合計", HedgeFormat.money(pool.cashTotal))
        if (!pool.hasCashAccount) HedgeHint("尚未選擇現金帳戶，現金當作 0。")
        HedgeLabelValue("期貨權益", HedgeFormat.money(pool.equity))
        HedgeLabelValue("總池", HedgeFormat.money(pool.pool), emphasized = true)
        // 卡 53：T = 避險基礎 × 比例
        HedgeLabelValue("目標（避險基礎 ${HedgeFormat.bp(rules.reserveTargetBp)}）", HedgeFormat.money(pool.reserveTarget))
        HedgeLabelValue("達成率", pool.achievementRate?.let { HedgeFormat.percent(it, decimals = 2) } ?: "—")
        // 說明書 v0.11：空單取利拆出來的獎勵只能花，不算進總池
        if (rewardBalance > 0L) HedgeLabelValue("獎勵帳戶（不算進總池）", HedgeFormat.money(rewardBalance))

        if (!pool.hasMarginRecord) {
            HedgeHint("尚未輸入維持率，期貨權益與原始保證金當作 0，不給建議。")
        }
        if (!pool.hasBaseValue) {
            HedgeHint("沒有勾選避險標的，目標當作 0，不給建議。")
        }
        if (pool.hasAdvice) {
            if (pool.difference >= 0L) {
                HedgeLabelValue("超過目標", HedgeFormat.money(pool.difference))
                if (pool.claims.unspent > 0L) {
                    HedgeLabelValue("先扣還沒花的可花", HedgeFormat.signedMoney(-pool.claims.unspent))
                }
            } else {
                HedgeLabelValue("還差多少到目標", HedgeFormat.money(pool.gap), valueColor = MaterialTheme.colorScheme.error)
            }
            HedgeLabelValue("可買回", HedgeFormat.money(pool.buyable), emphasized = true)
            pool.distanceToFloor?.let {
                HedgeLabelValue("距 ${rules.maintenanceFloorPct}% 的漲幅（估）", HedgeFormat.percent(it))
            }
            HorizontalDivider()
            AdviceLines(pool, rules)
        }

        OutlinedButton(onClick = onOpenCashAccounts, modifier = Modifier.fillMaxWidth()) {
            Text("選擇現金帳戶")
        }

        pool.addShort?.let { AddShortLines(it, pool, rules, referenceContractCode) }
    }
}

/** 參考建議文字（架構 6.9 表格的「建議文字」欄） */
@Composable
private fun AdviceLines(pool: ReservePool, rules: HedgeRules) {
    when {
        pool.buyable > 0L -> {
            Text(
                "參考：先用現金帳戶 ${HedgeFormat.money(pool.buyFromCash)}" +
                    if (pool.buyFromWithdraw > 0L) "，不夠的 ${HedgeFormat.money(pool.buyFromWithdraw)} 從期貨出金" else ""
            )
            if (pool.withdrawExceedsBase) {
                HedgeHint("先顧維持率：現在最多拿 ${HedgeFormat.money(pool.buyableNow)}，再多會壓低維持率。", isError = true)
            }
            if (pool.claims.reserved > 0L) {
                HedgeHint("池子裡有 ${HedgeFormat.money(pool.claims.reserved)} 是未平倉價差的預留金，虧滿時要付，可買回沒有扣掉它。")
            }
            HedgeHint(
                "買進後避險基礎變大，目標也會變高。想買完仍達標，0050 這種權重 1 的先買 " +
                    "${HedgeFormat.money(ReservePoolCalculator.buyableKeepingTarget(pool.buyable, rules.reserveTargetBp))} 以內。"
            )
            HedgeHint("買了照平常記交易就好，不用另外記買回。")
        }

        pool.gap > 0L -> {
            Text("參考：先補池子，還不買回。")
            if (pool.sellReference > 0L) {
                Text("參考：可賣 ${rules.sellSymbol} 補現金，參考上限 ${HedgeFormat.money(pool.sellReference)}")
            }
        }

        pool.difference > 0L -> Text("參考：超過目標的錢先留給可花，還不買回。")

        else -> Text("參考：總池剛好等於目標值。")
    }
}

/** 加空資金（架構 6.9「加空」各列）；沿用輔助 A 的「少加一口」 */
@Composable
private fun AddShortLines(add: AddShortFunding, pool: ReservePool, rules: HedgeRules, referenceContractCode: String?) {
    HorizontalDivider()
    // 雜項 23：建議改成候選組合後，這裡仍是用參考契約單一契約加空估算，標明是哪個契約
    val contractText = referenceContractCode?.let { "以 $it " } ?: ""
    Text("加空資金（${contractText}加空 ${add.suggestedAddLots} 口估算）", fontWeight = FontWeight.Bold)
    if (add.isMarginPerLotMissing) {
        HedgeHint("契約設定的每口原始保證金還是 0，算不出加空所需資金。請到「契約設定」輸入。", isError = true)
        return
    }
    HedgeLabelValue("加空所需資金", HedgeFormat.money(add.requiredForSuggested))
    HedgeHint("${add.suggestedAddLots} 口 × 每口原始保證金 ${HedgeFormat.money(add.marginPerLot)} × ${rules.maintenanceBasePct}%")
    HedgeLabelValue("可動用（現金 ＋ 可出金）", "${HedgeFormat.money(add.available)}（${HedgeFormat.money(pool.cashTotal)} ＋ ${HedgeFormat.money(pool.withdrawable)}）")
    HedgeLabelValue("可賣 ${rules.sellSymbol} 上限", HedgeFormat.money(add.sellCap))

    when {
        add.affordableAddLots == add.suggestedAddLots -> Text(
            if (add.toSell > 0L) {
                "參考：加 ${add.affordableAddLots} 口，需賣出 ${rules.sellSymbol} 約 ${HedgeFormat.money(add.toSell)}"
            } else {
                "參考：加 ${add.affordableAddLots} 口，用現金與可出金即可"
            }
        )

        add.affordableAddLots > 0L -> {
            Text(
                "參考：資金不足，本次只加 ${add.affordableAddLots} 口，下個檢查點再補" +
                    if (add.toSell > 0L) "；需賣出 ${rules.sellSymbol} 約 ${HedgeFormat.money(add.toSell)}" else "",
                color = MaterialTheme.colorScheme.error
            )
            HedgeHint("加滿 ${add.suggestedAddLots} 口還差 ${HedgeFormat.money(add.shortfall)}")
        }

        else -> {
            Text("參考：資金不足，本次連 1 口都不夠，下個檢查點再補", color = MaterialTheme.colorScheme.error)
            HedgeHint("加滿 ${add.suggestedAddLots} 口還差 ${HedgeFormat.money(add.shortfall)}")
        }
    }
}
