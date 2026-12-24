package com.example.stock.core.data.hedge

import androidx.room.Entity
import androidx.room.PrimaryKey

/** option_reserve_clear 表（v40，2026-12-24）：虧損準備歸零紀錄，按一次「歸零」一列；還原就是刪掉那列 */
@Entity(tableName = "option_reserve_clear")
data class OptionReserveClearEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    /** ISO 日期 */
    val date: String,
    /** 歸零當時的餘額（元），> 0 */
    val amount: Long
)
