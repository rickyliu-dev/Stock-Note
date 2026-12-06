package com.example.stock.feature.swing.common

import com.example.stock.core.domain.swing.model.SwingQuarter

/** 季結算的一組路由（卡 41）。GRAPH 是整組的入口（首頁的按鈕導到這裡），進去的起始畫面是總覽頁 */
object SwingRoutes {
    const val GRAPH = "swing"
    const val OVERVIEW = "swing/overview"
    const val SETTINGS = "swing/settings"

    const val ARG_MODE = "mode"
    const val ARG_YEAR = "year"
    const val ARG_QUARTER = "quarter"

    /** 結算頁：mode 是 [MODE_NEW]（新結算）或 [MODE_EDIT]（修改最後一季） */
    const val SETTLEMENT = "swing/settlement/{$ARG_MODE}/{$ARG_YEAR}/{$ARG_QUARTER}"
    const val MODE_NEW = "new"
    const val MODE_EDIT = "edit"

    /** 結算某一季（新結算） */
    fun settle(quarter: SwingQuarter): String = "swing/settlement/$MODE_NEW/${quarter.year}/${quarter.quarter}"

    /** 修改最後一季 */
    fun edit(quarter: SwingQuarter): String = "swing/settlement/$MODE_EDIT/${quarter.year}/${quarter.quarter}"
}
