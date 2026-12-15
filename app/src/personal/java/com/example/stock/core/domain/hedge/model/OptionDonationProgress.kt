package com.example.stock.core.domain.hedge.model

/**
 * 捐款進度（年份 = max(今年, 捐款起始年)；卡 57，2026-12-14 決定：一年先捐 3,600，從收租可花的錢裡出）。
 *
 * @param year 今年（裝置本地日期）
 * @param target 每年捐款目標（元）
 * @param donated 今年已捐（元）
 * @param remaining 今年還差 = max(0, 目標 − 已捐)
 */
data class OptionDonationProgress(
    val year: Int,
    val target: Long,
    val donated: Long,
    val remaining: Long
)
