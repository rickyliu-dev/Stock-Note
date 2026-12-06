package com.example.stock.core.domain.swing.model

/** 季結算設定頁、結算頁要的資料（卡 41） */
data class SwingSettingsData(
    val settings: SwingSettings,
    val buckets: List<SwingAllocationBucket>,
    val accounts: List<SwingAccount>
)
