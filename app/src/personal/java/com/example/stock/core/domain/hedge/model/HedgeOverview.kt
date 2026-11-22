package com.example.stock.core.domain.hedge.model

import java.math.BigDecimal
import kotlinx.datetime.LocalDate

/**
 * 週檢視頁的全部資料（避險功能架構 8.1），由 ObserveHedgeOverviewUseCase 算出。
 *
 * @param baseValue 避險基礎（元）
 * @param notional 空單名目（空單、多單、淨額）
 * @param netShortLots 淨空單口數 = 未平倉空單口數 − 未平倉多單口數，小於 0 時當作 0
 * @param openValuations 未平倉部位與估值
 * @param uncomputablePositions 契約設定找不到的未平倉部位：不計入名目，畫面要標示「有部位無法計算」
 * @param hasPositionWithoutPrice 有部位用進場價代替現價（畫面加註「部分部位無現價」）
 * @param hasMultipleContracts 未平倉的空單有多種契約並存（此時不給建議口數）；多單不算
 * @param latestMargin 最新一筆維持率紀錄；沒有時為 null
 * @param maintenance latestMargin 的維持率計算結果；沒有紀錄時為 null
 * @param defaultOriginalMarginTotal 新增維持率紀錄時預設帶入的原始保證金合計（Σ 口數 × 每口原始保證金）；
 *        沒有部位或有契約的每口原始保證金還是 0 時為 null（不帶入）
 * @param targetLots 建議口數；只有「到檢查點、比例在區間外、只有一種契約、有現價」才有值
 * @param reservePool 備用金池（卡 29，架構 6.9）；取代輔助 A 的資金試算與手動活存
 * @param notionalPerLot 每口名目（建議口數用的那一口，架構 6.4）；多種契約並存或沒有現價時為 null
 */
data class HedgeOverview(
    val today: LocalDate,
    val rules: HedgeRules,
    val baseValue: Long,
    val notional: ShortNotional,
    val netShortLots: Long,
    val ratio: HedgeRatio,
    val openValuations: List<FuturesPositionValuation>,
    val uncomputablePositions: List<FuturesPosition>,
    val hasPositionWithoutPrice: Boolean,
    val hasMultipleContracts: Boolean,
    val latestMargin: MarginRecord?,
    val maintenance: Maintenance?,
    val defaultOriginalMarginTotal: Long?,
    val latestRebalance: RebalanceRecord?,
    val checkpoint: Checkpoint,
    val targetLots: TargetLots?,
    val reservePool: ReservePool? = null,
    val notionalPerLot: BigDecimal? = null
)
