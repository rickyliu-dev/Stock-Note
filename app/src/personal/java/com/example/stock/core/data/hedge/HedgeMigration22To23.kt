package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v22 → v23（估算維持率，2026-12-17）：margin_record 加 futuresPnlAtRecord、netTransfersAtRecord（都可為 null）。
 * 舊紀錄沒有這兩個值，要等下次輸入本週維持率才開始估算。
 */
object HedgeMigration22To23 : Migration(22, 23) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `margin_record` ADD COLUMN `futuresPnlAtRecord` INTEGER")
        db.execSQL("ALTER TABLE `margin_record` ADD COLUMN `netTransfersAtRecord` INTEGER")
    }
}
