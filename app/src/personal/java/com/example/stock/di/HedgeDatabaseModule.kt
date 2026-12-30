package com.example.stock.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.stock.BuildConfig
import com.example.stock.core.data.hedge.FuturesCashTransferDao
import com.example.stock.core.data.hedge.FuturesContractSpecDao
import com.example.stock.core.data.hedge.HedgeCashAccountConfigDao
import com.example.stock.core.data.hedge.HedgeCashBalanceDao
import com.example.stock.core.data.hedge.FuturesManualPriceDao
import com.example.stock.core.data.hedge.FuturesPositionDao
import com.example.stock.core.data.hedge.FuturesQuoteDao
import com.example.stock.core.data.hedge.HedgeDatabase
import com.example.stock.core.data.hedge.HedgeMigration17To18
import com.example.stock.core.data.hedge.HedgeMigration18To19
import com.example.stock.core.data.hedge.HedgeMigration19To20
import com.example.stock.core.data.hedge.HedgeMigration20To21
import com.example.stock.core.data.hedge.HedgeMigration21To22
import com.example.stock.core.data.hedge.HedgeMigration22To23
import com.example.stock.core.data.hedge.HedgeMigration23To24
import com.example.stock.core.data.hedge.HedgeMigration24To25
import com.example.stock.core.data.hedge.HedgeMigration25To26
import com.example.stock.core.data.hedge.HedgeMigration26To27
import com.example.stock.core.data.hedge.HedgeMigration27To28
import com.example.stock.core.data.hedge.HedgeMigration28To29
import com.example.stock.core.data.hedge.HedgeMigration29To30
import com.example.stock.core.data.hedge.HedgeMigration30To31
import com.example.stock.core.data.hedge.HedgeMigration31To32
import com.example.stock.core.data.hedge.HedgeMigration32To33
import com.example.stock.core.data.hedge.HedgeMigration33To34
import com.example.stock.core.data.hedge.HedgeMigration34To35
import com.example.stock.core.data.hedge.HedgeMigration35To36
import com.example.stock.core.data.hedge.HedgeMigration36To37
import com.example.stock.core.data.hedge.HedgeMigration37To38
import com.example.stock.core.data.hedge.HedgeMigration38To39
import com.example.stock.core.data.hedge.HedgeMigration39To40
import com.example.stock.core.data.hedge.HedgeMigration40To41
import com.example.stock.core.data.hedge.HedgeMigration41To42
import com.example.stock.core.data.hedge.HedgeMigration42To43
import com.example.stock.core.data.hedge.HedgeMigration43To44
import com.example.stock.core.data.hedge.OtherAssetDao
import com.example.stock.core.data.hedge.HedgeDecisionLogDao
import com.example.stock.core.data.hedge.HedgeWithdrawPresetDao
import com.example.stock.core.data.hedge.DebtDao
import com.example.stock.core.data.hedge.HedgeRatioPresetDao
import com.example.stock.core.data.hedge.TotalAssetDao
import com.example.stock.core.data.hedge.HedgeMigration9To10
import com.example.stock.core.data.hedge.HedgeRulesDao
import com.example.stock.core.data.hedge.HedgeSnapshotDao
import com.example.stock.core.data.hedge.HedgeSymbolConfigDao
import com.example.stock.core.data.hedge.MarginRecordDao
import com.example.stock.core.data.hedge.OptionIncomeTransferDao
import com.example.stock.core.data.hedge.OptionRentConfigDao
import com.example.stock.core.data.hedge.OptionReserveClearDao
import com.example.stock.core.data.hedge.OptionSpreadDao
import com.example.stock.core.data.hedge.RebalanceRecordDao
import com.example.stock.core.data.hedge.HedgeSymbolConfigRepositoryImpl
import com.example.stock.core.domain.hedge.HedgeSymbolConfigRepository
import com.example.stock.core.util.BackupTarget
import com.example.stock.core.util.driveFileNameFor
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Singleton

/**
 * 避險資料庫（只有 personal 有）：資料庫、DAO、Repository，
 * 以及加進核心 Set<BackupTarget>（見 src/main 的 BackupModule）的備份目標。
 */
@Module
@InstallIn(SingletonComponent::class)
object HedgeDatabaseModule {

    // 不使用 fallbackToDestructiveMigration()：遷移規則見 docs/database-migrations.md
    @Provides
    @Singleton
    fun provideHedgeDatabase(@ApplicationContext context: Context): HedgeDatabase =
        Room.databaseBuilder(
            context,
            HedgeDatabase::class.java,
            HedgeDatabase.DATABASE_NAME
        ).addMigrations(HedgeMigration9To10, HedgeMigration17To18, HedgeMigration18To19, HedgeMigration19To20, HedgeMigration20To21, HedgeMigration21To22, HedgeMigration22To23, HedgeMigration23To24, HedgeMigration24To25, HedgeMigration25To26, HedgeMigration26To27, HedgeMigration27To28, HedgeMigration28To29, HedgeMigration29To30, HedgeMigration30To31, HedgeMigration31To32, HedgeMigration32To33, HedgeMigration33To34, HedgeMigration34To35, HedgeMigration35To36, HedgeMigration36To37, HedgeMigration37To38, HedgeMigration38To39, HedgeMigration39To40, HedgeMigration40To41, HedgeMigration41To42, HedgeMigration42To43, HedgeMigration43To44).build()

    @Provides
    fun provideHedgeSymbolConfigDao(database: HedgeDatabase): HedgeSymbolConfigDao =
        database.hedgeSymbolConfigDao()

    @Provides
    fun provideFuturesContractSpecDao(database: HedgeDatabase): FuturesContractSpecDao =
        database.futuresContractSpecDao()

    @Provides
    fun provideFuturesManualPriceDao(database: HedgeDatabase): FuturesManualPriceDao =
        database.futuresManualPriceDao()

    @Provides
    fun provideFuturesPositionDao(database: HedgeDatabase): FuturesPositionDao =
        database.futuresPositionDao()

    @Provides
    fun provideHedgeRulesDao(database: HedgeDatabase): HedgeRulesDao =
        database.hedgeRulesDao()

    @Provides
    fun provideMarginRecordDao(database: HedgeDatabase): MarginRecordDao =
        database.marginRecordDao()

    @Provides
    fun provideRebalanceRecordDao(database: HedgeDatabase): RebalanceRecordDao =
        database.rebalanceRecordDao()

    @Provides
    fun provideHedgeSnapshotDao(database: HedgeDatabase): HedgeSnapshotDao =
        database.hedgeSnapshotDao()

    @Provides
    fun provideHedgeCashBalanceDao(database: HedgeDatabase): HedgeCashBalanceDao =
        database.hedgeCashBalanceDao()

    @Provides
    fun provideFuturesQuoteDao(database: HedgeDatabase): FuturesQuoteDao =
        database.futuresQuoteDao()

    @Provides
    fun provideHedgeCashAccountConfigDao(database: HedgeDatabase): HedgeCashAccountConfigDao =
        database.hedgeCashAccountConfigDao()

    @Provides
    fun provideFuturesCashTransferDao(database: HedgeDatabase): FuturesCashTransferDao =
        database.futuresCashTransferDao()

    // 卡 57：選擇權收租
    @Provides
    fun provideOptionSpreadDao(database: HedgeDatabase): OptionSpreadDao = database.optionSpreadDao()

    @Provides
    fun provideOptionRentConfigDao(database: HedgeDatabase): OptionRentConfigDao = database.optionRentConfigDao()

    @Provides
    fun provideOptionIncomeTransferDao(database: HedgeDatabase): OptionIncomeTransferDao =
        database.optionIncomeTransferDao()

    @Provides
    fun provideOptionReserveClearDao(database: HedgeDatabase): OptionReserveClearDao =
        database.optionReserveClearDao()

    // 2026-12-17：空單比例預設組
    @Provides
    fun provideHedgeRatioPresetDao(database: HedgeDatabase): HedgeRatioPresetDao = database.hedgeRatioPresetDao()

    // 2026-12-18：出金門檻預設組
    @Provides
    fun provideHedgeWithdrawPresetDao(database: HedgeDatabase): HedgeWithdrawPresetDao = database.hedgeWithdrawPresetDao()

    // 2026-12-19：避險決策紀錄
    @Provides
    fun provideHedgeDecisionLogDao(database: HedgeDatabase): HedgeDecisionLogDao = database.hedgeDecisionLogDao()

    // 2026-12-18：整體資產（含避險）
    @Provides
    fun provideTotalAssetDao(database: HedgeDatabase): TotalAssetDao = database.totalAssetDao()

    // 2026-12-18：質押和貸款
    @Provides
    fun provideDebtDao(database: HedgeDatabase): DebtDao = database.debtDao()

    // 2026-12-24：自己新增的其他資產
    @Provides
    fun provideOtherAssetDao(database: HedgeDatabase): OtherAssetDao = database.otherAssetDao()

    @Provides
    fun provideHedgeSymbolConfigRepository(
        impl: HedgeSymbolConfigRepositoryImpl
    ): HedgeSymbolConfigRepository = impl

    /** 舊備份可能沒有 hedge 檔，所以還原時缺少不算失敗 */
    @Provides
    @IntoSet
    fun provideHedgeBackupTarget(hedgeDatabase: HedgeDatabase): BackupTarget = object : BackupTarget {
        override val databaseName = HedgeDatabase.DATABASE_NAME
        override val driveFileName = driveFileNameFor("hedge_ledger", BuildConfig.APPLICATION_ID)
        override val database: RoomDatabase = hedgeDatabase
        override val required = false
    }
}
