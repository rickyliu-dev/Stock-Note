package com.example.stock.core.data.hedge

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.stock.core.data.stockmove.StockMoveLogDao
import com.example.stock.core.data.stockmove.StockMoveLogEntity
import com.example.stock.core.data.swing.SwingAllocationBucketDao
import com.example.stock.core.data.swing.SwingAllocationBucketEntity
import com.example.stock.core.data.swing.SwingConfigDao
import com.example.stock.core.data.swing.SwingConfigEntity
import com.example.stock.core.data.swing.SwingDebtRepaymentDao
import com.example.stock.core.data.swing.SwingDebtRepaymentEntity
import com.example.stock.core.data.swing.SwingSettlementAllocationEntity
import com.example.stock.core.data.swing.SwingSettlementDao
import com.example.stock.core.data.swing.SwingSettlementEntity
import com.example.stock.core.data.swing.SwingWithdrawalMarkDao
import com.example.stock.core.data.swing.SwingWithdrawalMarkEntity

/**
 * 避險資料庫（只有 personal 有），手機上的檔名 "hedge_database"。
 *
 * 版本號與核心 StockDatabase 各自獨立，從 1 開始。
 * 遷移規則與核心相同：不使用 destructive migration，版本紀錄見 docs/database-migrations.md。
 * v11 起也放波段帳戶季結算（卡 41，package core.data.swing）的表；swing 那邊不 import hedge，避免 package 循環。
 */
@Database(
    entities = [
        HedgeSymbolConfigEntity::class,
        FuturesContractSpecEntity::class,
        FuturesManualPriceEntity::class,
        FuturesPositionEntity::class,
        HedgeRulesEntity::class,
        MarginRecordEntity::class,
        RebalanceRecordEntity::class,
        HedgeSnapshotEntity::class,
        HedgeCashBalanceEntity::class,
        FuturesQuoteEntity::class,
        HedgeCashAccountConfigEntity::class,
        SwingConfigEntity::class,
        SwingAllocationBucketEntity::class,
        SwingSettlementEntity::class,
        SwingSettlementAllocationEntity::class,
        SwingWithdrawalMarkEntity::class,
        FuturesCashTransferEntity::class,
        SwingDebtRepaymentEntity::class,
        OptionSpreadEntity::class,
        OptionRentConfigEntity::class,
        OptionIncomeTransferEntity::class,
        HedgeRatioPresetEntity::class,
        TotalAssetSnapshotEntity::class,
        TotalAssetConfigEntity::class,
        DebtRecordEntity::class,
        HedgeWithdrawPresetEntity::class,
        LoanRateChangeEntity::class,
        LoanBalanceCorrectionEntity::class,
        HedgeDecisionLogEntity::class,
        TotalAssetManualEntity::class,
        PledgeCompanyEntity::class,
        OtherAssetEntity::class,
        OtherAssetValueEntity::class,
        OptionReserveClearEntity::class,
        PledgePrincipalChangeEntity::class,
        StockMoveLogEntity::class
    ],
    version = 44,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
        AutoMigration(from = 5, to = 6, spec = HedgeMigration5To6::class),
        AutoMigration(from = 6, to = 7),
        AutoMigration(from = 7, to = 8),
        AutoMigration(from = 8, to = 9),
        // 9 → 10：只改資料（台股代號去後綴），手寫 HedgeMigration9To10，在 HedgeDatabaseModule 加入
        AutoMigration(from = 10, to = 11),
        // 11 → 12（卡 53）：hedge_rules 加資金規則 v1.0 的四個參數
        AutoMigration(from = 11, to = 12),
        // 12 → 13（卡 55）：rebalance_record 加實際市值與空單價位
        AutoMigration(from = 12, to = 13),
        // 13 → 14（卡 56）：新增 futures_cash_transfer（期貨出入金紀錄）
        AutoMigration(from = 13, to = 14),
        // 14 → 15（雜項 28）：新增 swing_debt_repayment（季結算以外償還欠帳）
        AutoMigration(from = 14, to = 15),
        // 15 → 16（說明書 v0.11 空單取利獎勵）：hedge_rules 加 shortProfitRewardPct、futures_cash_transfer 加 rewardAmount
        AutoMigration(from = 15, to = 16),
        AutoMigration(from = 16, to = 17)
        // 17 → 18（卡 57 收租買回連動現貨）：option_income_transfer 加 coreTransactionId，手寫 HedgeMigration17To18，在 HedgeDatabaseModule 加入
        // 18 → 19（避險頁改版）：option_spread 加 expiryDate，手寫 HedgeMigration18To19，在 HedgeDatabaseModule 加入
        // 19 → 20（建議 SC／SP）：option_rent_config 加 strikeIntervalPoints，手寫 HedgeMigration19To20，在 HedgeDatabaseModule 加入
        // 20 → 21（捐款起始年）：option_rent_config 加 donationStartYear，手寫 HedgeMigration20To21，在 HedgeDatabaseModule 加入
        // 21 → 22（可花／撥捐款連動期貨出金）：option_income_transfer 加 futuresTransferId，手寫 HedgeMigration21To22，在 HedgeDatabaseModule 加入
        // 22 → 23（估算維持率）：margin_record 加 futuresPnlAtRecord、netTransfersAtRecord，手寫 HedgeMigration22To23，在 HedgeDatabaseModule 加入
        // 23 → 24（空單比例預設組）：新增 hedge_ratio_preset、hedge_rules 加 selectedRatioPresetId，現在的比例變成第一組；手寫 HedgeMigration23To24，在 HedgeDatabaseModule 加入
        // 24 → 25（整體資產含避險）：新增 total_asset_snapshot、total_asset_config；手寫 HedgeMigration24To25，在 HedgeDatabaseModule 加入
        // 25 → 26（質押和貸款）：新增 debt_record、total_asset_snapshot 加 debt；手寫 HedgeMigration25To26，在 HedgeDatabaseModule 加入
        // 26 → 27（出金門檻預設組）：新增 hedge_withdraw_preset、hedge_rules 加 selectedWithdrawPresetId，現在的維持率三個門檻變成第一組；手寫 HedgeMigration26To27，在 HedgeDatabaseModule 加入
        // 27 → 28（估算維持率不重複算收租）：margin_record 加 openSpreadIdsAtRecord；手寫 HedgeMigration27To28，在 HedgeDatabaseModule 加入
        // 28 → 29（貸款利率調整）：新增 loan_rate_change；手寫 HedgeMigration28To29，在 HedgeDatabaseModule 加入
        // 29 → 30（避險決策紀錄）：新增 hedge_decision_log；手寫 HedgeMigration29To30，在 HedgeDatabaseModule 加入
        // 30 → 31（手動補整體資產紀錄）：新增 total_asset_manual；手寫 HedgeMigration30To31，在 HedgeDatabaseModule 加入
        // 31 → 32（負債年利率三位小數）：debt_record、loan_rate_change 的 annualRateBp 改成 annualRatePpm（×100）；手寫 HedgeMigration31To32，在 HedgeDatabaseModule 加入
        // 32 → 33（貸款剩餘本金校正）：新增 loan_balance_correction；手寫 HedgeMigration32To33，在 HedgeDatabaseModule 加入
        // 33 → 34（貸款利息算法）：debt_record 加 interestMethod（重建表，舊資料 MONTHLY）；手寫 HedgeMigration33To34，在 HedgeDatabaseModule 加入
        // 34 → 35（質押公司）：新增 pledge_company、debt_record 加 pledgeCompanyId，舊質押照名稱建公司；手寫 HedgeMigration34To35，在 HedgeDatabaseModule 加入
        // 35 → 36（改比例不溯及既往）：option_spread 加記錄當時的四個比例、futures_cash_transfer 加 rewardPct；手寫 HedgeMigration35To36，在 HedgeDatabaseModule 加入
        // 36 → 37（維持率直接算進出入金）：margin_record 加 transferIdsAtRecord；手寫 HedgeMigration36To37，在 HedgeDatabaseModule 加入
        // 37 → 38（自己新增其他資產）：新增 other_asset、other_asset_value、total_asset_manual 的 debt 改成可為 null；手寫 HedgeMigration37To38，在 HedgeDatabaseModule 加入
        // 38 → 39（其他資產「這是現金」）：other_asset 加 isCash；手寫 HedgeMigration38To39，在 HedgeDatabaseModule 加入
        // 39 → 40（虧損準備歸零）：新增 option_reserve_clear；手寫 HedgeMigration39To40，在 HedgeDatabaseModule 加入
        // 40 → 41（質押每日計息）：新增 pledge_principal_change；手寫 HedgeMigration40To41，在 HedgeDatabaseModule 加入
        // 41 → 42（波段季結算每個帳戶各自一條）：swing_settlement 等四張表加 accountId；手寫 HedgeMigration41To42，在 HedgeDatabaseModule 加入
        // 42 → 43（股票換帳戶）：新增 stock_move；手寫 HedgeMigration42To43，在 HedgeDatabaseModule 加入
        // 43 → 44（最大獲利扣手續費和稅）：option_spread 加兩腳點數、種類、每口手續費，option_rent_config 加三種每口手續費；手寫 HedgeMigration43To44，在 HedgeDatabaseModule 加入
    ]
)
abstract class HedgeDatabase : RoomDatabase() {
    abstract fun hedgeSymbolConfigDao(): HedgeSymbolConfigDao
    abstract fun futuresContractSpecDao(): FuturesContractSpecDao
    abstract fun futuresManualPriceDao(): FuturesManualPriceDao
    abstract fun futuresPositionDao(): FuturesPositionDao
    abstract fun hedgeRulesDao(): HedgeRulesDao
    abstract fun marginRecordDao(): MarginRecordDao
    abstract fun rebalanceRecordDao(): RebalanceRecordDao
    abstract fun hedgeSnapshotDao(): HedgeSnapshotDao
    abstract fun hedgeCashBalanceDao(): HedgeCashBalanceDao
    abstract fun futuresQuoteDao(): FuturesQuoteDao
    abstract fun hedgeCashAccountConfigDao(): HedgeCashAccountConfigDao
    abstract fun swingConfigDao(): SwingConfigDao
    abstract fun swingAllocationBucketDao(): SwingAllocationBucketDao
    abstract fun swingSettlementDao(): SwingSettlementDao
    abstract fun swingWithdrawalMarkDao(): SwingWithdrawalMarkDao
    abstract fun futuresCashTransferDao(): FuturesCashTransferDao
    abstract fun swingDebtRepaymentDao(): SwingDebtRepaymentDao
    abstract fun optionSpreadDao(): OptionSpreadDao
    abstract fun optionRentConfigDao(): OptionRentConfigDao
    abstract fun optionIncomeTransferDao(): OptionIncomeTransferDao
    abstract fun optionReserveClearDao(): OptionReserveClearDao
    abstract fun hedgeRatioPresetDao(): HedgeRatioPresetDao
    abstract fun totalAssetDao(): TotalAssetDao
    abstract fun debtDao(): DebtDao
    abstract fun otherAssetDao(): OtherAssetDao
    abstract fun hedgeWithdrawPresetDao(): HedgeWithdrawPresetDao
    abstract fun hedgeDecisionLogDao(): HedgeDecisionLogDao
    abstract fun stockMoveLogDao(): StockMoveLogDao

    companion object {
        const val DATABASE_NAME = "hedge_database"
    }
}
