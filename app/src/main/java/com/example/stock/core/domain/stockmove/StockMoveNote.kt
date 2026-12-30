package com.example.stock.core.domain.stockmove

/**
 * 換帳戶時自動補的入金／出金，備註的固定寫法（2026-12-30）。
 * 使用者在現金帳戶看得懂這筆是什麼；之後把同一檔移回來時，也靠開頭的代號找到當初補的那筆來抵掉。
 * 備註被改掉也沒關係，只是移回來時不會抵掉，改成再補一筆相反的，現金一樣不變。
 */
object StockMoveNote {

    private const val PREFIX = "換帳戶："

    fun movedOut(symbol: String, name: String, targetName: String): String =
        "$PREFIX${label(symbol, name)} 移到「$targetName」，現金不變"

    fun movedIn(symbol: String, name: String, sourceName: String): String =
        "$PREFIX${label(symbol, name)} 從「$sourceName」移來，現金不變"

    /** 是不是這一檔換帳戶時補的 */
    fun isFor(note: String, symbol: String): Boolean =
        note.startsWith(PREFIX) && note.removePrefix(PREFIX).substringBefore(' ') == symbol

    private fun label(symbol: String, name: String): String = if (name.isBlank() || name == symbol) symbol else "$symbol $name"
}
