package com.example.stock.core.data.hedge

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.stock.core.data.swing.SwingAllocationBucketDao
import com.example.stock.core.data.swing.SwingAllocationBucketEntity
import com.example.stock.core.data.swing.SwingConfigDao
import com.example.stock.core.data.swing.SwingConfigEntity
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
        SwingWithdrawalMarkEntity::class
    ],
    version = 11,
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
        AutoMigration(from = 10, to = 11)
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

    companion object {
        const val DATABASE_NAME = "hedge_database"
    }
}
