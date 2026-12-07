package com.example.stock.core.domain.model

data class HomeSort(
    val order: HomeSortOrder = HomeSortOrder.DEFAULT,
    val descending: Boolean = true
)
