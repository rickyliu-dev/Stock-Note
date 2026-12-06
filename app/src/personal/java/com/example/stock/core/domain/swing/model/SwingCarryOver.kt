package com.example.stock.core.domain.swing.model

/** 上一季結算帶到下一季的值（卡 41） */
data class SwingCarryOver(
    /** 下一季的 B = 上一季的 L */
    val startBase: Long,
    /** 下一季的 E = 上一季的 N */
    val carriedDebt: Long
)
