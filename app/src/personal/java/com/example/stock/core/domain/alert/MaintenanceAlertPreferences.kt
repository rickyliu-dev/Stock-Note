package com.example.stock.core.domain.alert

import com.example.stock.core.domain.debt.PledgeAlertLevel

import kotlinx.coroutines.flow.Flow

/**
 * 維持率通知的開關（2026-12-19）。預設都關：打開時畫面會先要通知權限。
 * @param hedgeEnabled 期貨估算維持率跌破下限、或達到出金門檻時通知
 * @param pledgeEnabled 質押維持率跌破注意線、補錢線時通知
 */
data class MaintenanceAlertSettings(
    val hedgeEnabled: Boolean = false,
    val pledgeEnabled: Boolean = false
) {
    val anyEnabled: Boolean get() = hedgeEnabled || pledgeEnabled
}

/** 開關和上一次檢查的狀態存在 DataStore（只是設定，不升避險資料庫版本） */
interface MaintenanceAlertPreferences {
    val settingsFlow: Flow<MaintenanceAlertSettings>

    /** 打開或關掉時都清掉上一次的狀態，所以重新打開時如果已經在線外，會馬上通知一次 */
    suspend fun setHedgeEnabled(enabled: Boolean)

    /** 上一次檢查時期貨估算維持率在哪一段；沒檢查過是 null */
    suspend fun lastHedgeZone(): HedgeAlertZone?

    suspend fun setLastHedgeZone(zone: HedgeAlertZone?)

    /** 同 setHedgeEnabled，打開或關掉都清掉每筆質押上一次的狀態 */
    suspend fun setPledgeEnabled(enabled: Boolean)

    /** 上一次檢查時每筆質押（負債 id）在哪一段；沒檢查過的不在裡面 */
    suspend fun lastPledgeLevels(): Map<Long, PledgeAlertLevel>

    suspend fun setLastPledgeLevels(levels: Map<Long, PledgeAlertLevel>)

    /** 清掉這幾筆質押上一次的狀態（換算法或改到別家公司時），下次檢查當成第一次（2026-12-23） */
    suspend fun clearPledgeLevels(debtIds: Set<Long>)
}

/** 推通知（Android 通知在 data 層） */
interface MaintenanceAlertNotifier {
    fun notify(alerts: List<MaintenanceAlert>)

    /** 送一則測試通知，確認手機有允許通知；沒有權限時回 false */
    fun notifyTest(): Boolean
}

/** 背景定時檢查的排程（WorkManager 在 data 層） */
interface MaintenanceAlertScheduler {
    /** 有任何一個通知打開、或桌面上有小工具，就排每 30 分鐘一次；都沒有就取消 */
    fun apply(settings: MaintenanceAlertSettings)
}

/** 每筆質押上一次的狀態存成「id:等級,id:等級」，例如 3:WATCH,5:OK（存壞的那一段直接略過） */
object PledgeAlertLevelCodec {
    fun encode(levels: Map<Long, PledgeAlertLevel>): String =
        levels.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value.name}" }

    fun decode(text: String?): Map<Long, PledgeAlertLevel> {
        if (text.isNullOrBlank()) return emptyMap()
        return text.split(",").mapNotNull { part ->
            val id = part.substringBefore(":").toLongOrNull() ?: return@mapNotNull null
            val level = PledgeAlertLevel.entries.firstOrNull { it.name == part.substringAfter(":") }
                ?: return@mapNotNull null
            id to level
        }.toMap()
    }
}
