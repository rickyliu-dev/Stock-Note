package com.example.stock.core.domain.repository

import com.example.stock.core.domain.model.MarketConstants
import com.example.stock.core.domain.model.AccountProfitModes
import com.example.stock.core.domain.model.AutoBackupInterval
import com.example.stock.core.domain.model.CostBasisMethod
import com.example.stock.core.domain.model.DashboardSettingItem
import com.example.stock.core.domain.model.GoogleDriveAccount
import com.example.stock.core.domain.model.HomeSort
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    data class TwSettings(
        val feeRate: String = MarketConstants.Taiwan.DEFAULT_FEE_RATE,
        val discount: String = MarketConstants.Taiwan.DISCOUNT,
        val minFee: String = MarketConstants.Taiwan.DEFAULT_MIN_FEE,
        val showPreDeduct: Boolean = false
    )

    val lastUpdateTimestampFlow: Flow<Long>
    suspend fun setLastUpdateTimestamp(timestamp: Long)

    val currentAccountIdFlow: Flow<Long>
    suspend fun setCurrentAccountId(id: Long)

    val twSettingsFlow: Flow<TwSettings>
    suspend fun saveTwSettings(feeRate: String, discount: String, minFee: String, enabled: Boolean)

    // 詳情頁看板版面：已補齊新項目、名稱為目前版本 (見 DashboardLayout.normalize)
    val dashboardSettingsFlow: Flow<List<DashboardSettingItem>>
    suspend fun saveDashboardSettings(settings: List<DashboardSettingItem>)

    val includeDividendsFlow: Flow<Boolean>
    suspend fun setIncludeDividends(include: Boolean)

    // 損益顯示模式：true＝累積損益、false＝庫存損益；每個帳戶各記一份
    val accountProfitModesFlow: Flow<AccountProfitModes>
    suspend fun setCumulativeProfitMode(accountId: Long, cumulative: Boolean)

    // 目前帳戶的損益顯示模式：詳情頁與設定頁預覽跟著首頁的帳戶走
    val cumulativeProfitModeFlow: Flow<Boolean>

    // 沖銷方式：決定已實現損益、剩餘成本與每筆買入的預估損益 (預設平均成本法)
    val costBasisMethodFlow: Flow<CostBasisMethod>
    suspend fun setCostBasisMethod(method: CostBasisMethod)

    // 詳情頁每筆買入是否顯示預估損益（顯示設定，預設顯示）
    val showLotProfitFlow: Flow<Boolean>
    suspend fun setShowLotProfit(show: Boolean)

    // 交易紀錄卡片是否使用一排三欄的精簡排版
    val compactTransactionCardFlow: Flow<Boolean>
    suspend fun setCompactTransactionCard(compact: Boolean)

    // 首頁是否顯示「最後更新」時間（顯示設定，預設顯示）
    val showLastUpdateTimeFlow: Flow<Boolean>
    suspend fun setShowLastUpdateTime(show: Boolean)

    // 首頁持股列是否顯示報價來源標籤（盤中／收盤等，顯示設定，預設顯示）
    val showQuoteLabelFlow: Flow<Boolean>
    suspend fun setShowQuoteLabel(show: Boolean)

    // 自動備份到 Google Drive 的頻率
    val autoBackupIntervalFlow: Flow<AutoBackupInterval>
    suspend fun setAutoBackupInterval(interval: AutoBackupInterval)

    // 已授權雲端備份的 Google 帳號；null 代表未登入
    val googleDriveAccountFlow: Flow<GoogleDriveAccount?>
    suspend fun setGoogleDriveAccount(account: GoogleDriveAccount?)

    // 首頁股票清單的排序方式
    val homeSortFlow: Flow<HomeSort>
    suspend fun setHomeSort(sort: HomeSort)
}