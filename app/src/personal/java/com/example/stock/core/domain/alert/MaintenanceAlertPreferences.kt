package com.example.stock.core.domain.alert

import kotlinx.coroutines.flow.Flow

/**
 * 維持率通知的開關（2026-12-19）。預設都關：打開時畫面會先要通知權限。
 * @param hedgeEnabled 期貨估算維持率跌破下限、或達到出金門檻時通知
 */
data class MaintenanceAlertSettings(
    val hedgeEnabled: Boolean = false
) {
    val anyEnabled: Boolean get() = hedgeEnabled
}

/** 開關和上一次檢查的狀態存在 DataStore（只是設定，不升避險資料庫版本） */
interface MaintenanceAlertPreferences {
    val settingsFlow: Flow<MaintenanceAlertSettings>

    /** 打開或關掉時都清掉上一次的狀態，所以重新打開時如果已經在線外，會馬上通知一次 */
    suspend fun setHedgeEnabled(enabled: Boolean)

    /** 上一次檢查時期貨估算維持率在哪一段；沒檢查過是 null */
    suspend fun lastHedgeZone(): HedgeAlertZone?

    suspend fun setLastHedgeZone(zone: HedgeAlertZone?)
}

/** 推通知（Android 通知在 data 層） */
interface MaintenanceAlertNotifier {
    fun notify(alerts: List<MaintenanceAlert>)

    /** 送一則測試通知，確認手機有允許通知；沒有權限時回 false */
    fun notifyTest(): Boolean
}

/** 背景定時檢查的排程（WorkManager 在 data 層） */
interface MaintenanceAlertScheduler {
    /** 有任何一個通知打開就排每 30 分鐘一次，都關掉就取消 */
    fun apply(settings: MaintenanceAlertSettings)
}
