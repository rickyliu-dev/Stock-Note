package com.example.stock.core.domain.hedge.model

import java.math.BigDecimal
import kotlinx.datetime.LocalDate

/**
 * 週檢視頁的全部資料（避險功能架構 8.1），由 ObserveHedgeOverviewUseCase 算出。
 *
 * @param baseValue 避險基礎（元）
 * @param notional 空單名目（空單、多單、淨額）
 * @param netShortLots 淨空單口數（雜項 20）= Σ 各契約 max(0, 空單口數 − 同契約多單口數)，不分月份；
 *        只有一種契約的空單時就是參考契約的口數。別的契約的多單不減，列在 unmatchedLongs
 * @param unmatchedLongs 沒有同契約空單可以抵銷的多單（例如空小台、多 SRF 鎖利），依契約列出；名目已算進 notional
 * @param openValuations 未平倉部位與估值
 * @param expiredOpenPositions 已過預估結算日仍未平倉的部位（雜項 21）；只提示，名目與比例照樣計入
 * @param uncomputablePositions 契約設定找不到的未平倉部位：不計入名目，畫面要標示「有部位無法計算」
 * @param hasPositionWithoutPrice 有部位用進場價代替現價（畫面加註「部分部位無現價」）
 * @param hasMultipleContracts 未平倉的空單有多種契約並存（此時不給建議口數）；多單不算
 * @param latestMargin 最新一筆維持率紀錄；沒有時為 null
 * @param marginTransferChange 輸入維持率之後的期貨淨入金（元，出金是負數，2026-12-23）；沒有紀錄時 0
 * @param maintenance 用 [marginEquity] 算的維持率；沒有紀錄時為 null
 * @param maintenanceAction 維持率的參考動作（卡 54）：出金／不動／補回；沒有紀錄或原始保證金為 0 時 null
 * @param maintenanceEstimate 估算維持率（2026-12-17，只當參考）：輸入的權益數加上之後的損益變化與淨入金；
 *        沒有紀錄、紀錄是 v23 以前存的（沒有快照）、或現在算不出累計損益時 null
 * @param defaultOriginalMarginTotal 新增維持率紀錄時預設帶入的原始保證金合計（Σ 口數 × 每口原始保證金）；
 *        沒有部位或有契約的每口原始保證金還是 0 時為 null（不帶入）
 * @param targetLots 建議口數；只有「到檢查點、比例在區間外、只有一種契約、有現價」才有值
 * @param reservePool 備用金池（卡 29，架構 6.9）；取代輔助 A 的資金試算與手動活存
 * @param notionalPerLot 每口名目（建議口數用的那一口，架構 6.4）；多種契約並存或沒有現價時為 null
 * @param referenceContractCode 參考契約代碼（建議口數用哪個契約加減）；notionalPerLot 為 null 時也是 null
 * @param combos 多契約候選組合（雜項 23）：只有「到檢查點、比例在區間外」才算；只列調整後落在區間內的，最多 3 個，沒有就是空清單
 * @param comboContracts 參與組合的契約與每口名目（契約設定裡有價格的契約；沒價格的不列）
 * @param otherNetNotional 其他淨名目 = 淨名目（空 − 多，不截斷）− 口數 × 每口名目，可為負數；
 *        notionalPerLot 為 null 時也是 null。再平衡紀錄反推調整前比例用
 * @param actualMarketValue 現貨實際市值（卡 55）：範圍同避險基礎、不乘權重；記錄再平衡時存起來
 * @param referenceShortPriceTimes100 參考契約當下的現價 ×100（卡 55）；多種契約的空單並存或沒有空單時 null
 * @param checkpointReset 到檢查點時的增加金額與建議賣出（卡 55）；未到檢查點或沒有再平衡紀錄時 null
 */
data class HedgeOverview(
    val today: LocalDate,
    val rules: HedgeRules,
    val baseValue: Long,
    val notional: ShortNotional,
    val netShortLots: Long,
    val unmatchedLongs: List<ContractLots> = emptyList(),
    val ratio: HedgeRatio,
    val openValuations: List<FuturesPositionValuation>,
    val uncomputablePositions: List<FuturesPosition>,
    val expiredOpenPositions: List<FuturesPosition> = emptyList(),
    val hasPositionWithoutPrice: Boolean,
    val hasMultipleContracts: Boolean,
    val latestMargin: MarginRecord?,
    val marginTransferChange: Long = 0L,
    val maintenance: Maintenance?,
    val maintenanceAction: MaintenanceAction? = null,
    val maintenanceEstimate: MaintenanceEstimate? = null,
    val defaultOriginalMarginTotal: Long?,
    val latestRebalance: RebalanceRecord?,
    val checkpoint: Checkpoint,
    val targetLots: TargetLots?,
    val reservePool: ReservePool? = null,
    val notionalPerLot: BigDecimal? = null,
    val referenceContractCode: String? = null,
    val combos: List<HedgeCombo> = emptyList(),
    val comboContracts: List<ComboContract> = emptyList(),
    val otherNetNotional: BigDecimal? = null,
    val actualMarketValue: Long = 0L,
    val referenceShortPriceTimes100: Long? = null,
    val checkpointReset: CheckpointReset? = null
) {
    /** 現在的權益總值（元）：最後一次輸入的，加減之後記的期貨出入金；維持率、可出金、備用金池都用這個。沒有紀錄時 null */
    val marginEquity: Long? get() = latestMargin?.let { it.equity + marginTransferChange }
}
