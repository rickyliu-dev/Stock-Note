package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v35 → v36（改比例不溯及既往，2026-12-23）：把當時用的比例存在每一筆紀錄上，欄位都是 INTEGER、可為 null。
 *
 * option_spread：
 * - takeProfitSpendBp：已取利的補 5000（50%）。刻意不用現在設定的值：設定可能已經改過，以前的取利是照 50% 分的。
 * - rentKeepBp、rentBuyBackBp：已平倉的補 3333、3333（約各 1/3）。
 * - reserveSpendBp：全部留 null = 舊規則，退回的預留金和租金一起分三份。升級後才平倉的組會記下當時的取利可花比例。
 *
 * futures_cash_transfer：
 * - rewardPct：空單取利出金用的 X，從 獎勵 ÷ 出金 四捨五入到整數百分比推回來；一般出入金是 null。
 *
 * 原本的欄位都不動。
 */
object HedgeMigration35To36 : Migration(35, 36) {

    override fun migrate(db: SupportSQLiteDatabase) {
        listOf("takeProfitSpendBp", "rentKeepBp", "rentBuyBackBp", "reserveSpendBp").forEach {
            db.execSQL("ALTER TABLE `option_spread` ADD COLUMN `$it` INTEGER")
        }
        db.execSQL("UPDATE `option_spread` SET `takeProfitSpendBp` = 5000 WHERE `takeProfitAmount` IS NOT NULL")
        db.execSQL("UPDATE `option_spread` SET `rentKeepBp` = 3333, `rentBuyBackBp` = 3333 WHERE `closeDate` IS NOT NULL")

        db.execSQL("ALTER TABLE `futures_cash_transfer` ADD COLUMN `rewardPct` INTEGER")
        db.execSQL(
            "UPDATE `futures_cash_transfer` SET `rewardPct` = (`rewardAmount` * 200 + `amount`) / (`amount` * 2) " +
                "WHERE `rewardAmount` > 0 AND `amount` > 0"
        )
    }
}
