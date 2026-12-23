package com.example.stock.core.data.hedge

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * debt_record 表（v26，2026-12-18；v32 年利率改成 ppm）：質押和貸款，一筆一列。
 * type 存 DebtType 的名字（PLEDGE／LOAN）；日期存 ISO 字串 yyyy-MM-dd。
 * 質押的 name 是存檔當下的公司名稱，畫面用 pledge_company 現在的名稱（v35）。
 * 質押的 termMonths、monthlyPayment 是 null；貸款的 pledgedSymbol、pledgedShares 是 null。
 */
@Entity(tableName = "debt_record")
data class DebtRecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val type: String,
    val name: String,
    /** 質押：目前借款；貸款：原始本金（元） */
    val principal: Long,
    /** 年利率 ppm（2.4% → 24000、0.775% → 7750）；v32 以前是 bp 欄位 annualRateBp */
    val annualRatePpm: Long,
    val startDate: String,
    val termMonths: Int?,
    /** 自己填的月付金；null = 用期數算 */
    val monthlyPayment: Long?,
    val pledgedSymbol: String?,
    val pledgedShares: Long?,
    val note: String,
    /** 貸款利息算法，存 InterestMethod 的名字（MONTHLY／ACTUAL_DAYS），v34 加；質押是 MONTHLY */
    val interestMethod: String,
    /** 質押屬於哪家公司（pledge_company.id），v35 加；貸款是 null */
    val pledgeCompanyId: Long?
)
