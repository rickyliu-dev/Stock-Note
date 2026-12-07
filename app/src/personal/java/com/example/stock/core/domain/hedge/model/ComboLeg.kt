package com.example.stock.core.domain.hedge.model

/**
 * 組合裡的一個契約要調整幾口空單（雜項 23）。
 *
 * @param lotsChange 正數 = 加空，負數 = 減空；不會是 0
 */
data class ComboLeg(
    val contractCode: String,
    val lotsChange: Long
)
