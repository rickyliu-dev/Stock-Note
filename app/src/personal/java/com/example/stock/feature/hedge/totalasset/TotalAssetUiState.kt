package com.example.stock.feature.hedge.totalasset

import com.example.stock.core.domain.totalasset.TotalAssetPeriodChange
import com.example.stock.core.domain.totalasset.TotalAssetRange
import com.example.stock.core.domain.totalasset.TotalAssetSnapshot

/** 帳戶多選的一列 */
data class TotalAssetAccountRow(
    val accountId: Long,
    val name: String,
    val checked: Boolean,
    /** 有開現金管理才算得到現金；沒開時只算股票 */
    val hasCash: Boolean
)

/**
 * 整體資產頁（2026-12-18）。
 *
 * @param points 區間內的紀錄，由舊到新
 * @param percents 和 points 一一對應的漲跌 %（相對區間第一天）；第一天合計 ≤ 0 時是空清單
 * @param latest 最新一筆（通常是今天）
 * @param followsAllAccounts 還沒選過帳戶：預設全部新台幣帳戶，之後新增的帳戶也自動算
 */
data class TotalAssetUiState(
    val isLoaded: Boolean = false,
    val range: TotalAssetRange = TotalAssetRange.MONTH,
    val points: List<TotalAssetSnapshot> = emptyList(),
    val percents: List<Double> = emptyList(),
    val periodChange: TotalAssetPeriodChange? = null,
    val latest: TotalAssetSnapshot? = null,
    val accounts: List<TotalAssetAccountRow> = emptyList(),
    val followsAllAccounts: Boolean = true
)
