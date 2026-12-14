package com.example.stock.core.domain.hedge.model

/**
 * 一筆價差算出來的數字（卡 57，追蹤表的公式欄），由 OptionSpreadCalculator 算。
 *
 * @param widthPoints 價差寬度（點）= |賣方 − 買方|
 * @param earlyCloseThresholdTimes100 提前平倉門檻（點 ×100）= 寬度 − 收到點數
 * @param maxLoss 最大虧損（元）= 提前平倉門檻 × 每點金額 × 組數
 * @param maxProfit 最大獲利（元）= 收到點數 × 每點金額 × 組數
 */
data class OptionSpreadFigures(
    val widthPoints: Long,
    val earlyCloseThresholdTimes100: Long,
    val maxLoss: Long,
    val maxProfit: Long
)
