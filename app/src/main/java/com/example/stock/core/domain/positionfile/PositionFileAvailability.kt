package com.example.stock.core.domain.positionfile

/**
 * 這個版本有沒有「部位檔」（2026-12-28）：Pro 才有，Basic 給家人用，設定頁不顯示、也不會多要雲端權限。
 * 由各 flavor 的 PositionFileAvailabilityModule 綁定。
 */
interface PositionFileAvailability {
    val enabled: Boolean
}
