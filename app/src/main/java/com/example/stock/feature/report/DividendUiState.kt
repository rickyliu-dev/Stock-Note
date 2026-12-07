package com.example.stock.feature.report

import com.example.stock.core.domain.DividendStatistics

data class DividendUiState(
    val isLoading: Boolean = true,
    val years: List<DividendStatistics.YearDividend> = emptyList(),
    val selected: DividendStatistics.YearDividend? = null,
    val allYearsTotal: Double = 0.0
)
