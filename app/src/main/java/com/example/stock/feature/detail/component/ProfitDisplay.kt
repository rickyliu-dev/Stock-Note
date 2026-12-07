package com.example.stock.feature.detail.component

import androidx.compose.ui.graphics.Color

data class ProfitDisplay(
    val amountText: String,
    val percentageText: String,
    val color: Color,
    val rawValue: Double
)
