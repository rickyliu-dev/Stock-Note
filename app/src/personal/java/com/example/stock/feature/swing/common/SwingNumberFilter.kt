package com.example.stock.feature.swing.common

/**
 * 數字欄位輸入時只留下數字（雜項 28）：數字鍵盤有時仍打得出空白、逗號等字元，貼上的文字也可能夾雜。
 * signed：允許開頭一個負號；decimal：允許一個小數點。
 */
object SwingNumberFilter {

    fun filter(text: String, signed: Boolean, decimal: Boolean): String {
        val result = StringBuilder()
        var hasDot = false
        text.forEach { c ->
            when {
                c.isAsciiDigit() -> result.append(c)
                // 全形或其他鍵盤的負號都當成 '-'
                signed && c in MINUS_SIGNS && result.isEmpty() -> result.append('-')
                decimal && c == '.' && !hasDot -> {
                    hasDot = true
                    result.append(c)
                }
            }
        }
        return result.toString()
    }

    private fun Char.isAsciiDigit() = this in '0'..'9'

    private val MINUS_SIGNS = setOf('-', '−', '－')
}
