package com.example.stock.feature.report

import com.example.stock.core.domain.RealizedProfitStatistics

data class RealizedUiState(
    val isLoading: Boolean = true,
    val years: List<RealizedProfitStatistics.YearRealized> = emptyList(),
    val selected: RealizedProfitStatistics.YearRealized? = null,
    val allYearsTotal: Double = 0.0,
    val costBasisLabel: String = ""
)
