package com.example.stock.core.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val currency: String = "TWD",
    val initialBalance: Double = 0.0,
    val note: String = "",
    val isCashManagementEnabled: Boolean = false
)
