package com.example.stock.core.domain.swing.model

/**
 * 總覽頁可以看結算紀錄的一個帳戶（2026-12-30）。
 * @param id 核心帳戶 id，或 [SwingRecordOwner] 的特別值
 */
data class SwingAccountTab(val id: Long, val name: String)
