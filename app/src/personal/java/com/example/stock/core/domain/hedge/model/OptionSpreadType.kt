package com.example.stock.core.domain.hedge.model

/**
 * 收租價差的型態（卡 57，架構 15.1）。追蹤表的「型態」欄填 Call／Put。
 *
 * @param label 畫面上的名稱
 */
enum class OptionSpreadType(val label: String) {
    /** Bear Call：賣低履約價 Call、買高履約價 Call（買方履約價 > 賣方）。最大虧損算進風險預算 */
    CALL("Bear Call"),

    /** Bull Put：賣高履約價 Put、買低履約價 Put（買方履約價 < 賣方）。只顯示，不算進風險預算 */
    PUT("Bull Put")
}
