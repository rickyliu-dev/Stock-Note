package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v41 → v42（波段季結算每個帳戶各自一條，2026-12-30）：swing_settlement、swing_settlement_allocation、
 * swing_withdrawal_mark、swing_debt_repayment 都加 accountId。
 *
 * 舊紀錄一律先填 0（還沒確認是哪個帳戶），不在這裡猜：更新前可能就換過波段帳戶，而且遷移時讀不到核心的交易。
 * 打開 App 後由 AssignLegacySwingRecordsUseCase 找證據歸戶，找不到就請使用者選。
 *
 * 主鍵要加 accountId，SQLite 不能直接改主鍵，所以結算和分配明細重建一次，其他欄位照抄，金額都不變。
 */
object HedgeMigration41To42 : Migration(41, 42) {

    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `swing_settlement_new` (" +
                "`accountId` INTEGER NOT NULL, `year` INTEGER NOT NULL, `quarter` INTEGER NOT NULL, " +
                "$SETTLEMENT_VALUE_DEFINITIONS, PRIMARY KEY(`accountId`, `year`, `quarter`))"
        )
        db.execSQL(
            "INSERT INTO `swing_settlement_new` (`accountId`, `year`, `quarter`, $SETTLEMENT_VALUES) " +
                "SELECT 0, `year`, `quarter`, $SETTLEMENT_VALUES FROM `swing_settlement`"
        )
        db.execSQL("DROP TABLE `swing_settlement`")
        db.execSQL("ALTER TABLE `swing_settlement_new` RENAME TO `swing_settlement`")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `swing_settlement_allocation_new` (" +
                "`accountId` INTEGER NOT NULL, `year` INTEGER NOT NULL, `quarter` INTEGER NOT NULL, " +
                "`sortOrder` INTEGER NOT NULL, `name` TEXT NOT NULL, `ratioBp` INTEGER NOT NULL, `amount` INTEGER NOT NULL, " +
                "PRIMARY KEY(`accountId`, `year`, `quarter`, `sortOrder`))"
        )
        db.execSQL(
            "INSERT INTO `swing_settlement_allocation_new` (`accountId`, `year`, `quarter`, `sortOrder`, `name`, `ratioBp`, `amount`) " +
                "SELECT 0, `year`, `quarter`, `sortOrder`, `name`, `ratioBp`, `amount` FROM `swing_settlement_allocation`"
        )
        db.execSQL("DROP TABLE `swing_settlement_allocation`")
        db.execSQL("ALTER TABLE `swing_settlement_allocation_new` RENAME TO `swing_settlement_allocation`")

        db.execSQL("ALTER TABLE `swing_withdrawal_mark` ADD COLUMN `accountId` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `swing_debt_repayment` ADD COLUMN `accountId` INTEGER NOT NULL DEFAULT 0")
    }

    private const val SETTLEMENT_VALUE_DEFINITIONS =
        "`startBase` INTEGER NOT NULL, `newCapital` INTEGER NOT NULL, `carriedDebt` INTEGER NOT NULL, " +
            "`endCash` INTEGER NOT NULL, `endHoldings` INTEGER NOT NULL, `withdrawn` INTEGER NOT NULL, " +
            "`profitShareBp` INTEGER NOT NULL, `cashCapBp` INTEGER NOT NULL, " +
            "`benchmarkStartPriceTimes100` INTEGER, `benchmarkEndPriceTimes100` INTEGER, `settledDate` TEXT NOT NULL"

    private const val SETTLEMENT_VALUES =
        "`startBase`, `newCapital`, `carriedDebt`, `endCash`, `endHoldings`, `withdrawn`, " +
            "`profitShareBp`, `cashCapBp`, `benchmarkStartPriceTimes100`, `benchmarkEndPriceTimes100`, `settledDate`"
}
