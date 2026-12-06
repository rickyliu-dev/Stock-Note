package com.example.stock.feature.swing.settings

/** 設定頁的一個分配項目欄位（卡 41）；key 只用來讓清單穩定重組，不存資料庫 */
data class SwingBucketForm(
    val key: Long,
    val name: String,
    val percent: String
)
