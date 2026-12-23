package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v34 → v35（質押公司，2026-12-23）：新增 pledge_company，debt_record 加 pledgeCompanyId（INTEGER，可為 null，貸款是 null）。
 *
 * 舊質押照名稱建公司：名稱去掉空白（含全形）、不分英文大小寫一樣的算同一家，用最早借的那筆的寫法當公司名稱。
 * - 算法都先是 COMBINED（整合）；96b32bb 那版在手機設定裡選過「單筆」的，由 PledgeCompanyRepositoryImpl 接過來。
 * - 預設年利率：那家的質押年利率都一樣（而且大於 0）才帶過來，不一樣就留空。
 *
 * debt_record 只加欄位，借款、利率、日期、股票、備註、id 都不動。
 */
object HedgeMigration34To35 : Migration(34, 35) {

    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `pledge_company` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, " +
                "`ratioMode` TEXT NOT NULL, " +
                "`defaultRatePpm` INTEGER)"
        )
        db.execSQL("ALTER TABLE `debt_record` ADD COLUMN `pledgeCompanyId` INTEGER")
        // d = 每家最早借的那筆（同一天看 id）；s = 同一家的全部
        db.execSQL(
            "INSERT INTO `pledge_company` (`name`, `ratioMode`, `defaultRatePpm`) " +
                "SELECT d.`name`, 'COMBINED', " +
                "(SELECT CASE WHEN MIN(s.`annualRatePpm`) = MAX(s.`annualRatePpm`) AND MIN(s.`annualRatePpm`) > 0 " +
                "THEN MIN(s.`annualRatePpm`) END FROM `debt_record` s " +
                "WHERE s.`type` = 'PLEDGE' AND ${key("s.`name`")} = ${key("d.`name`")}) " +
                "FROM `debt_record` d WHERE d.`type` = 'PLEDGE' AND NOT EXISTS (" +
                "SELECT 1 FROM `debt_record` e WHERE e.`type` = 'PLEDGE' AND ${key("e.`name`")} = ${key("d.`name`")} " +
                "AND (e.`startDate` < d.`startDate` OR (e.`startDate` = d.`startDate` AND e.`id` < d.`id`))) " +
                "ORDER BY d.`startDate`, d.`id`"
        )
        db.execSQL(
            "UPDATE `debt_record` SET `pledgeCompanyId` = (SELECT c.`id` FROM `pledge_company` c " +
                "WHERE ${key("c.`name`")} = ${key("`debt_record`.`name`")}) WHERE `type` = 'PLEDGE'"
        )
    }

    /** 和 PledgeCompany.keyOf 一樣的判斷，寫成 SQL：拿掉半形空白、全形空白、不換行空白、Tab、換行，再轉小寫 */
    private fun key(column: String): String =
        listOf("char(32)", "char(12288)", "char(160)", "char(9)", "char(10)", "char(13)")
            .fold(column) { sql, blank -> "REPLACE($sql, $blank, '')" }
            .let { "LOWER($it)" }
}
