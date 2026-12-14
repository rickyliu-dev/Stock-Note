package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v17 → v18（卡 57，2026-12-14）：收租買回改成和核心現貨買進成對記錄，option_income_transfer 加 coreTransactionId（可為 null）。
 * 用手寫遷移而不是 AutoMigration：v17 已經裝在手機上測試，但 17.json 還沒 commit，AutoMigration 需要它才能產生。
 * 舊的買回紀錄沒有核心那筆，留 null。
 */
object HedgeMigration17To18 : Migration(17, 18) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `option_income_transfer` ADD COLUMN `coreTransactionId` INTEGER")
    }
}
