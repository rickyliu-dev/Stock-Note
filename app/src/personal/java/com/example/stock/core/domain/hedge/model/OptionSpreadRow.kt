package com.example.stock.core.domain.hedge.model

/** 選擇權收租頁的一列：價差＋算出來的數字（卡 57） */
data class OptionSpreadRow(
    val spread: OptionSpread,
    val figures: OptionSpreadFigures
)
