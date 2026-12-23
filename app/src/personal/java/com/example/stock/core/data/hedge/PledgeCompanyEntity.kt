package com.example.stock.core.data.hedge

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * pledge_company 表（v35，2026-12-23）：質押公司，一家一列；debt_record.pledgeCompanyId 指到這裡（不建外鍵）。
 * 還有質押時不能刪（DebtDao.deleteCompanyIfEmpty）。
 */
@Entity(tableName = "pledge_company")
data class PledgeCompanyEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    /** 維持率算法，存 PledgeRatioMode 的名字（COMBINED 整合／SEPARATE 單筆） */
    val ratioMode: String,
    /** 預設年利率 ppm（3% → 30000）；沒填是 null。只在新增質押時帶入 */
    val defaultRatePpm: Long?
)
