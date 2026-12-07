package com.example.stock.feature.report

import com.example.stock.core.domain.ReturnStatistics

data class ReturnUiState(
    val isLoading: Boolean = true,
    val portfolio: ReturnStatistics.PortfolioReturn? = null
)
