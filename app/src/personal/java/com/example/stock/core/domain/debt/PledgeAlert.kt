package com.example.stock.core.domain.debt

import com.example.stock.core.domain.hedge.model.HedgeInputException
import kotlinx.coroutines.flow.Flow

/** 質押維持率現在在哪一段（2026-12-18） */
enum class PledgeAlertLevel(val label: String) {
    OK("正常"),
    WATCH("注意"),
    TOP_UP("要先補錢")
}

/**
 * 質押維持率的兩條提醒線（整數 %，在避險設定改）。
 * 預設：低於 200% 注意（黃字），低於 160% 要先補錢（紅字）。
 * 一般券商 130% 追繳，提早補才來得及，所以兩條線都要比它高一些，但這裡不擋，照你填的。
 *
 * @param watchPercent 低於這個顯示「注意」
 * @param topUpPercent 低於這個顯示「要先補錢」，一定比 watchPercent 小
 */
data class PledgeAlertThresholds(
    val watchPercent: Int = DEFAULT_WATCH_PERCENT,
    val topUpPercent: Int = DEFAULT_TOP_UP_PERCENT
) {
    fun levelOf(maintenancePercent: Double): PledgeAlertLevel = when {
        maintenancePercent < topUpPercent -> PledgeAlertLevel.TOP_UP
        maintenancePercent < watchPercent -> PledgeAlertLevel.WATCH
        else -> PledgeAlertLevel.OK
    }

    companion object {
        const val DEFAULT_WATCH_PERCENT = 200
        const val DEFAULT_TOP_UP_PERCENT = 160
        const val MIN_PERCENT = 100
        const val MAX_PERCENT = 1000
        val DEFAULT = PledgeAlertThresholds()

        /** 檢查設定值；不合理時丟 HedgeInputException，訊息直接顯示在對話框 */
        fun validated(watchPercent: Int, topUpPercent: Int): PledgeAlertThresholds {
            val range = MIN_PERCENT..MAX_PERCENT
            if (watchPercent !in range || topUpPercent !in range) {
                throw HedgeInputException("提醒線要在 $MIN_PERCENT% 到 $MAX_PERCENT% 之間")
            }
            if (topUpPercent >= watchPercent) {
                throw HedgeInputException("「要先補錢」的線要比「注意」的線低")
            }
            return PledgeAlertThresholds(watchPercent, topUpPercent)
        }

        /** 讀存檔用：沒存過或存壞了就回預設，不讓畫面壞掉 */
        fun fromStored(watchPercent: Int?, topUpPercent: Int?): PledgeAlertThresholds = try {
            validated(watchPercent ?: DEFAULT_WATCH_PERCENT, topUpPercent ?: DEFAULT_TOP_UP_PERCENT)
        } catch (e: HedgeInputException) {
            DEFAULT
        }
    }
}

/** 兩條提醒線、每家公司的維持率算法存在 DataStore（只是設定，不升避險資料庫版本） */
interface PledgeAlertPreferences {
    val thresholdsFlow: Flow<PledgeAlertThresholds>

    suspend fun setThresholds(thresholds: PledgeAlertThresholds)

    /** 選了「單筆」的公司（[PledgeCompany.keyOf]）；不在裡面的都是「整合」（2026-12-23） */
    val separateCompaniesFlow: Flow<Set<String>>

    suspend fun setRatioMode(companyKey: String, mode: PledgeRatioMode)
}
