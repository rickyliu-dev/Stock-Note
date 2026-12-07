package com.example.stock.feature.report

import androidx.compose.ui.graphics.Color

/** 每月長條圖選取月份的顏色（雜項 17） */
object MonthlyBarColors {

    /** 選到的長條加深：RGB 各乘以 0.75，透明度不變 */
    fun darken(color: Color, factor: Float = 0.75f): Color =
        Color(red = color.red * factor, green = color.green * factor, blue = color.blue * factor, alpha = color.alpha)
}
