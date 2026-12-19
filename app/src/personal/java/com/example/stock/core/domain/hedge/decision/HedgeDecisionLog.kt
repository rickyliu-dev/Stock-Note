package com.example.stock.core.domain.hedge.decision

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate

/** 切換的是哪一種預設組（2026-12-19） */
enum class HedgeDecisionKind(val label: String) {
    /** 空單比例預設組：區間下限、目標、區間上限 */
    RATIO("空單比例"),

    /** 出金門檻預設組：維持率下限、基準、出金門檻 */
    WITHDRAW("出金門檻")
}

/**
 * 一筆避險決策紀錄（2026-12-19，hedge.db 的 hedge_decision_log）：在避險頁切換空單比例或出金門檻預設組時自動記一筆，
 * 原因選填。之後回頭看當時為什麼這樣判斷。
 *
 * 預設組的名稱和數字在切換當下抄一份存起來：之後改名、改數字或刪掉那一組，紀錄還是當時的樣子。
 *
 * @param date 切換的日期（本地時間）
 * @param createdAt 切換的時間，同一天多筆時排序和顯示時刻用
 * @param fromName 切換前選中的那一組名稱；切換前不屬於任何一組時是 null
 * @param fromSummary 切換前的數字，例如「25%–35%（目標 30%）」
 * @param toName 切換到哪一組
 * @param toSummary 切換後的數字
 * @param reason 原因，可以是空字串；之後可以在紀錄頁補或改
 * @param maintenancePctTimes100 當時的維持率 ×100（估算維持率優先，沒有時用最後輸入的）：316.67% → 31667；都沒有時 null
 * @param hedgeRatioBp 當時的避險比例（bp）：19.16% → 1916；算不出來時 null
 */
data class HedgeDecisionLog(
    val id: Long = 0L,
    val date: LocalDate,
    val createdAt: Instant,
    val kind: HedgeDecisionKind,
    val fromPresetId: Long?,
    val fromName: String?,
    val fromSummary: String,
    val toPresetId: Long,
    val toName: String,
    val toSummary: String,
    val reason: String = "",
    val maintenancePctTimes100: Long? = null,
    val hedgeRatioBp: Long? = null
) {
    companion object {
        /** 原因最多幾個字：一兩句話就好 */
        const val REASON_MAX_LENGTH = 100
    }
}

/** 切換當下的避險狀態（只當紀錄，不影響切換） */
data class HedgeDecisionContext(
    val maintenancePctTimes100: Long? = null,
    val hedgeRatioBp: Long? = null
)
