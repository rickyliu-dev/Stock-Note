package com.example.stock.core.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class DashboardSettingItem(
    val id: DashboardIds,
    val title: String,
    val isVisible: Boolean = true
)