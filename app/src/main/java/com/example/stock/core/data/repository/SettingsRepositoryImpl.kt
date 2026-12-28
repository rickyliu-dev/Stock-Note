package com.example.stock.core.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.stock.core.domain.model.MarketConstants
import com.example.stock.core.domain.model.AccountProfitModes
import com.example.stock.core.domain.model.AutoBackupInterval
import com.example.stock.core.domain.model.CostBasisMethod
import com.example.stock.core.data.model.DashboardLayout
import com.example.stock.core.domain.model.DashboardSettingItem
import com.example.stock.core.domain.model.GoogleDriveAccount
import com.example.stock.core.domain.model.HomeSort
import com.example.stock.core.domain.model.HomeSortOrder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton
import com.example.stock.core.domain.repository.SettingsRepository

private val Context.dataStore by preferencesDataStore(name = "settings")

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dataStore: DataStore<Preferences>
) : SettingsRepository {
    companion object {
        val TW_FEE_RATE = stringPreferencesKey("tw_fee_rate")
        val TW_DISCOUNT = stringPreferencesKey("tw_discount")
        val TW_MIN_FEE = stringPreferencesKey("tw_min_fee")
        val SHOW_PRE_DEDUCT_COST = booleanPreferencesKey("show_pre_deduct_cost")
        val DASHBOARD_SETTINGS = stringPreferencesKey("dashboard_settings_json")
        val INCLUDE_DIVIDENDS = booleanPreferencesKey("include_dividends")
        // 舊版全部帳戶共用的損益模式：只讀不寫，給還沒切換過的帳戶當預設
        val CUMULATIVE_PROFIT_MODE = booleanPreferencesKey("cumulative_profit_mode")
        // 各帳戶的損益模式，後面接帳戶 id
        private const val ACCOUNT_PROFIT_MODE_PREFIX = "cumulative_profit_mode_account_"
        val COST_BASIS_METHOD = stringPreferencesKey("cost_basis_method")
        val CURRENT_ACCOUNT_ID = longPreferencesKey("current_account_id")
        val LAST_UPDATE_TIMESTAMP = longPreferencesKey("last_update_timestamp")
        val COMPACT_TRANSACTION_CARD = booleanPreferencesKey("compact_transaction_card")
        val SHOW_LAST_UPDATE_TIME = booleanPreferencesKey("show_last_update_time")
        val SHOW_QUOTE_LABEL = booleanPreferencesKey("show_quote_label")
        val SHOW_LOT_PROFIT = booleanPreferencesKey("show_lot_profit")
        val AUTO_BACKUP_INTERVAL = stringPreferencesKey("auto_backup_interval")
        val HOME_SORT_ORDER = stringPreferencesKey("home_sort_order")
        val HOME_SORT_DESCENDING = booleanPreferencesKey("home_sort_descending")
        val GOOGLE_DRIVE_EMAIL = stringPreferencesKey("google_drive_email")
        val GOOGLE_DRIVE_DISPLAY_NAME = stringPreferencesKey("google_drive_display_name")
    }

    override val lastUpdateTimestampFlow: Flow<Long> = dataStore.data.map { preferences ->
        preferences[LAST_UPDATE_TIMESTAMP] ?: 0L
    }

    override suspend fun setLastUpdateTimestamp(timestamp: Long) {
        dataStore.edit { preferences ->
            preferences[LAST_UPDATE_TIMESTAMP] = timestamp
        }
    }

    override val currentAccountIdFlow: Flow<Long> = dataStore.data.map { preferences ->
        preferences.currentAccountId()
    }

    override suspend fun setCurrentAccountId(id: Long) {
        dataStore.edit { preferences ->
            preferences[CURRENT_ACCOUNT_ID] = id
        }
    }

    // 2. 讀取設定 (以 Flow 形式回傳，當資料改變時 UI 會自動收到通知)
    override val twSettingsFlow: Flow<SettingsRepository.TwSettings> = context.dataStore.data
        .map { preferences ->
            SettingsRepository.TwSettings(
                preferences[TW_FEE_RATE] ?: MarketConstants.Taiwan.DEFAULT_FEE_RATE,
                preferences[TW_DISCOUNT] ?: MarketConstants.Taiwan.DISCOUNT,
                preferences[TW_MIN_FEE] ?: MarketConstants.Taiwan.DEFAULT_MIN_FEE,
                showPreDeduct = preferences[SHOW_PRE_DEDUCT_COST] ?: false
            )
        }

    // 3. 儲存設定 (使用 suspend 確保非同步執行)
    override suspend fun saveTwSettings(feeRate: String, discount: String, minFee: String, enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[TW_FEE_RATE] = feeRate
            preferences[TW_DISCOUNT] = discount
            preferences[TW_MIN_FEE] = minFee
            preferences[SHOW_PRE_DEDUCT_COST] = enabled
        }
    }

    override val dashboardSettingsFlow: Flow<List<DashboardSettingItem>> = dataStore.data.map { prefs ->
        val json = prefs[DASHBOARD_SETTINGS]
        val saved = if (json != null) {
            try {
                Json.decodeFromString<List<DashboardSettingItem>>(json)
            } catch (e: Exception) {
                null // 解析失敗就用預設版面
            }
        } else null
        DashboardLayout.normalize(saved)
    }

    // 🟢 寫入：將 List 轉為 JSON 字串存入
    override suspend fun saveDashboardSettings(settings: List<DashboardSettingItem>) {
        val json = Json.encodeToString(settings)
        dataStore.edit { prefs ->
            prefs[DASHBOARD_SETTINGS] = json
        }
    }

    // 🟢 讀取含息開關狀態 (預設為 false，不含息)
    override val includeDividendsFlow: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[INCLUDE_DIVIDENDS] ?: false
    }

    // 🟢 切換含息開關
    override suspend fun setIncludeDividends(include: Boolean) {
        dataStore.edit { preferences ->
            preferences[INCLUDE_DIVIDENDS] = include
        }
    }

    // 各帳戶的損益顯示模式 (預設為累積損益)
    override val accountProfitModesFlow: Flow<AccountProfitModes> = dataStore.data
        .map { it.accountProfitModes() }
        .distinctUntilChanged()

    override suspend fun setCumulativeProfitMode(accountId: Long, cumulative: Boolean) {
        dataStore.edit { preferences ->
            preferences[booleanPreferencesKey("$ACCOUNT_PROFIT_MODE_PREFIX$accountId")] = cumulative
        }
    }

    // 帳戶與模式取自同一份設定，切換帳戶時不會拿到上一個帳戶的模式
    override val cumulativeProfitModeFlow: Flow<Boolean> = dataStore.data
        .map { it.accountProfitModes().isCumulative(it.currentAccountId()) }
        .distinctUntilChanged()

    private fun Preferences.currentAccountId(): Long = this[CURRENT_ACCOUNT_ID] ?: 1L

    private fun Preferences.accountProfitModes(): AccountProfitModes {
        val byAccount = asMap().entries.mapNotNull { (key, value) ->
            val accountId = key.name
                .takeIf { it.startsWith(ACCOUNT_PROFIT_MODE_PREFIX) }
                ?.removePrefix(ACCOUNT_PROFIT_MODE_PREFIX)
                ?.toLongOrNull()
            if (accountId != null && value is Boolean) accountId to value else null
        }.toMap()
        return AccountProfitModes(default = this[CUMULATIVE_PROFIT_MODE] ?: true, byAccount = byAccount)
    }

    // 🟢 成本計算方法
    override val costBasisMethodFlow: Flow<CostBasisMethod> = dataStore.data.map { preferences ->
        val methodStr = preferences[COST_BASIS_METHOD] ?: CostBasisMethod.AVERAGE_COST.name
        try {
            CostBasisMethod.valueOf(methodStr)
        } catch (e: Exception) {
            CostBasisMethod.AVERAGE_COST
        }
    }

    override suspend fun setCostBasisMethod(method: CostBasisMethod) {
        dataStore.edit { preferences ->
            preferences[COST_BASIS_METHOD] = method.name
        }
    }

    // 🟢 顯示設定：詳情頁每筆買入的預估損益
    override val showLotProfitFlow: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[SHOW_LOT_PROFIT] ?: true
    }

    override suspend fun setShowLotProfit(show: Boolean) {
        dataStore.edit { preferences ->
            preferences[SHOW_LOT_PROFIT] = show
        }
    }

    // 🟢 交易紀錄卡片排版
    override val compactTransactionCardFlow: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[COMPACT_TRANSACTION_CARD] ?: false
    }

    override suspend fun setCompactTransactionCard(compact: Boolean) {
        dataStore.edit { preferences ->
            preferences[COMPACT_TRANSACTION_CARD] = compact
        }
    }

    // 🟢 顯示設定：首頁最後更新時間
    override val showLastUpdateTimeFlow: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[SHOW_LAST_UPDATE_TIME] ?: true
    }

    override suspend fun setShowLastUpdateTime(show: Boolean) {
        dataStore.edit { preferences ->
            preferences[SHOW_LAST_UPDATE_TIME] = show
        }
    }

    // 🟢 顯示設定：持股列報價來源標籤
    override val showQuoteLabelFlow: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[SHOW_QUOTE_LABEL] ?: true
    }

    override suspend fun setShowQuoteLabel(show: Boolean) {
        dataStore.edit { preferences ->
            preferences[SHOW_QUOTE_LABEL] = show
        }
    }

    // 🟢 自動備份頻率
    override val autoBackupIntervalFlow: Flow<AutoBackupInterval> = dataStore.data.map { preferences ->
        val intervalStr = preferences[AUTO_BACKUP_INTERVAL] ?: AutoBackupInterval.OFF.name
        try {
            AutoBackupInterval.valueOf(intervalStr)
        } catch (e: Exception) {
            AutoBackupInterval.OFF
        }
    }

    override suspend fun setAutoBackupInterval(interval: AutoBackupInterval) {
        dataStore.edit { preferences ->
            preferences[AUTO_BACKUP_INTERVAL] = interval.name
        }
    }

    // 🟢 雲端備份的 Google 帳號
    override val googleDriveAccountFlow: Flow<GoogleDriveAccount?> = dataStore.data.map { preferences ->
        preferences[GOOGLE_DRIVE_EMAIL]?.let { email ->
            GoogleDriveAccount(email, preferences[GOOGLE_DRIVE_DISPLAY_NAME])
        }
    }

    override suspend fun setGoogleDriveAccount(account: GoogleDriveAccount?) {
        dataStore.edit { preferences ->
            if (account == null) {
                preferences.remove(GOOGLE_DRIVE_EMAIL)
                preferences.remove(GOOGLE_DRIVE_DISPLAY_NAME)
            } else {
                preferences[GOOGLE_DRIVE_EMAIL] = account.email
                val name = account.displayName
                if (name == null) preferences.remove(GOOGLE_DRIVE_DISPLAY_NAME)
                else preferences[GOOGLE_DRIVE_DISPLAY_NAME] = name
            }
        }
    }

    // 🟢 首頁排序
    override val homeSortFlow: Flow<HomeSort> = dataStore.data.map { preferences ->
        val orderStr = preferences[HOME_SORT_ORDER] ?: HomeSortOrder.DEFAULT.name
        val order = try {
            HomeSortOrder.valueOf(orderStr)
        } catch (e: Exception) {
            HomeSortOrder.DEFAULT
        }
        HomeSort(order, preferences[HOME_SORT_DESCENDING] ?: true)
    }

    override suspend fun setHomeSort(sort: HomeSort) {
        dataStore.edit { preferences ->
            preferences[HOME_SORT_ORDER] = sort.order.name
            preferences[HOME_SORT_DESCENDING] = sort.descending
        }
    }
}
