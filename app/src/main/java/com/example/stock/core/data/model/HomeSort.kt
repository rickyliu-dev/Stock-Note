package com.example.stock.core.data.model

data class HomeSort(
    val order: HomeSortOrder = HomeSortOrder.DEFAULT,
    val descending: Boolean = true
)
