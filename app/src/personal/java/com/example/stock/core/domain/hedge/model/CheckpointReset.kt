package com.example.stock.core.domain.hedge.model

/**
 * 檢查點的增加金額與建議賣出（卡 55，資金規則 v1.0；架構 6.5b）。只給參考數字。金額單位都是元。
 *
 * 增加金額 = 現在實際市值 − 上次實際市值 − 期間買進 ＋ 期間賣出（實際市值不乘權重，新投入的錢不算漲幅）。
 *
 * @param lastActualMarketValue 上次再平衡紀錄的實際市值；卡 55 之前的紀錄是 null（沒有起點）
 * @param actualMarketValue 現在的實際市值
 * @param period 期間買賣：日期晚於上次紀錄、到今天（含）
 * @param increase 增加金額；沒有起點時 null
 * @param reachedTarget 總池 ≥ T（卡 53）：決定用哪個賣出比例
 * @param sellBp 用的賣出比例（未達 T：resetSellBelowTargetBp；已達 T：resetSellAtTargetBp）
 * @param suggestedSell 建議賣出 = 增加金額 × 比例（增加金額 ≤ 0 或沒有起點時 0）
 * @param sellCap 單次賣出上限 = sellSymbol 持股市值 × sellCapBp
 * @param sellNow 本次可賣 = min(建議賣出, 上限)
 * @param deferred 其餘下個檢查點再賣 = 建議賣出 − 本次可賣（不存，下次重新算）
 * @param topUpFutures 先補期貨 = min(本次可賣, max(0, 原始保證金 × 基準% − 權益))；算不出來時 null
 * @param toCash 回到現金帳戶 = 本次可賣 − 先補期貨；算不出來時 null
 * @param isMarginPerLotMissing 有未平倉部位的契約每口原始保證金是 0：不算先補期貨
 * @param hasMarginRecord 有沒有維持率紀錄（權益用最新一筆）；沒有時不算先補期貨
 */
data class CheckpointReset(
    val lastActualMarketValue: Long?,
    val actualMarketValue: Long,
    val period: PeriodTrades,
    val increase: Long?,
    val reachedTarget: Boolean,
    val sellBp: Long,
    val suggestedSell: Long,
    val sellCap: Long,
    val sellNow: Long,
    val deferred: Long,
    val topUpFutures: Long?,
    val toCash: Long?,
    val isMarginPerLotMissing: Boolean,
    val hasMarginRecord: Boolean
) {
    /** 上次紀錄有實際市值，算得出增加金額 */
    val hasBaseline: Boolean get() = lastActualMarketValue != null
}
