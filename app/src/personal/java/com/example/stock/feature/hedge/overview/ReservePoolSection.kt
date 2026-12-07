package com.example.stock.feature.hedge.overview

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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
 * 要加空時，同一區下方多一段「加空資金」。
 */
@Composable
fun ReservePoolSection(
    pool: ReservePool,
    rules: HedgeRules,
    referenceContractCode: String? = null,
    onOpenCashAccounts: () -> Unit
) {
    HedgeSectionCard(title = "備用金池") {
        HedgeLabelValue("現金合計", HedgeFormat.money(pool.cashTotal))
        if (!pool.hasCashAccount) HedgeHint("尚未選擇現金帳戶，現金當作 0。")
        HedgeLabelValue("期貨權益", HedgeFormat.money(pool.equity))
        HedgeLabelValue("總池", HedgeFormat.money(pool.pool), emphasized = true)
        HedgeLabelValue(
            "目標值 T",
            "${HedgeFormat.money(pool.reserveTarget)}（原始保證金 ${HedgeFormat.money(pool.originalMarginTotal)} × ${HedgeFormat.weight(rules.reserveMultipleTimes100)}）"
        )

        if (!pool.hasMarginRecord) {
            HedgeHint("尚未輸入維持率，期貨權益與原始保證金當作 0，不給建議。")
        } else {
            if (pool.difference >= 0L) {
                HedgeLabelValue("差額（可買現貨）", HedgeFormat.signedMoney(pool.difference))
            } else {
                HedgeLabelValue("差額（缺口）", HedgeFormat.signedMoney(pool.difference), valueColor = MaterialTheme.colorScheme.error)
            }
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
                "參考：可買現貨約 ${HedgeFormat.money(pool.buyable)}：先用現金帳戶 ${HedgeFormat.money(pool.buyFromCash)}" +
                    if (pool.buyFromWithdraw > 0L) "，不夠的 ${HedgeFormat.money(pool.buyFromWithdraw)} 從期貨出金" else ""
            )
            if (pool.withdrawExceedsBase) {
                HedgeHint("出金後會低於維持率基準（可出金只有 ${HedgeFormat.money(pool.withdrawable)}）。", isError = true)
            }
        }

        pool.gap > 0L -> {
            Text("參考：低於目標值，不買現貨。")
            if (pool.sellReference > 0L) {
                Text("參考：可賣 ${rules.sellSymbol} 補現金，參考上限 ${HedgeFormat.money(pool.sellReference)}")
            }
        }

        else -> Text("參考：總池剛好等於目標值。")
    }
    if (pool.topUpToBase > 0L) {
        Text(
            "參考：補回 ${rules.maintenanceBasePct}% 需轉入 ${HedgeFormat.money(pool.topUpToBase)}",
            fontWeight = FontWeight.Bold
        )
        if (pool.topUpCashShort > 0L) {
            HedgeHint("現金不足 ${HedgeFormat.money(pool.topUpCashShort)}。", isError = true)
        }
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
    if (add.affordableAddLots > 0L) {
        HedgeLabelValue("加空後的 T", HedgeFormat.money(add.reserveTargetAfter))
        if (pool.pool < add.reserveTargetAfter) {
            HedgeHint("加空只是把現金搬進期貨，總池不變；加空後總池低於新的 T，缺口 ${HedgeFormat.money(add.reserveTargetAfter - pool.pool)}。")
        }
    }
}
