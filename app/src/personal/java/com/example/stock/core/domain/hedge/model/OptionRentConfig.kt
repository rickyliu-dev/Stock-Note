package com.example.stock.core.domain.hedge.model

/**
 * 選擇權收租的參數（卡 57，hedge.db 的 option_rent_config，固定一列）。沒有資料列時用 [DEFAULT]。
 *
 * @param pointValue 每點金額（元）：台指選擇權 50
 * @param strikeDistanceBp 履約價距離幅度：100 bp = 1%
 * @param lossShareBp 虧損佔比上限（最大虧損 ÷ 長方獲利）：3333 bp ≈ 1/3
 * @param withdrawBp 資金分配的提領比例，其餘回補：5000 bp = 50%
 */
data class OptionRentConfig(
    val pointValue: Long = 50L,
    val strikeDistanceBp: Long = 100L,
    val lossShareBp: Long = 3333L,
    val withdrawBp: Long = 5000L
) {
    companion object {
        val DEFAULT = OptionRentConfig()
    }
}
