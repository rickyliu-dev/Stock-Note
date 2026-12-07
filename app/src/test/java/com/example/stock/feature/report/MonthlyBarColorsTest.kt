package com.example.stock.feature.report

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

/** 雜項 17：選到的長條加深 */
class MonthlyBarColorsTest {

    @Test
    fun `RGB 各乘以 0_75 透明度不變`() {
        val darker = MonthlyBarColors.darken(Color(red = 0.8f, green = 0.4f, blue = 0.2f, alpha = 0.5f))

        assertEquals(0.6f, darker.red, 0.01f)
        assertEquals(0.3f, darker.green, 0.01f)
        assertEquals(0.15f, darker.blue, 0.01f)
        assertEquals(0.5f, darker.alpha, 0.01f)
    }
}
