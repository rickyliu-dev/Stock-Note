package com.example.stock.core.domain.asset

import com.example.stock.core.domain.asset.AssetStaleMark.PendingChange
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AssetStaleMarkTest {

    private val yesterday = LocalDate(2026, 12, 30)
    private val today = LocalDate(2026, 12, 31)
    private val tomorrow = LocalDate(2027, 1, 1)

    private fun change(id: String, date: LocalDate = today) = PendingChange(date, id)

    @Test
    fun `連續改動時保留最早的日期 只認最後一次改動`() {
        val first = AssetStaleMark.afterChange(null, yesterday, change("a"))
        val second = AssetStaleMark.afterChange(first, today, change("b"))

        assertEquals(AssetStaleMark(yesterday, change("b")), second)
        assertEquals(LocalDate(2026, 11, 1), AssetStaleMark.afterChange(second, LocalDate(2026, 11, 1), change("c")).from)
    }

    @Test
    fun `當天的改動 當天的點重寫後就不用提醒`() {
        assertNull(AssetStaleMark(today, change("a")).afterRecorded(today, "a"))
    }

    @Test
    fun `以前的改動 重寫今天的點之後還是要提醒`() {
        assertEquals(AssetStaleMark(yesterday), AssetStaleMark(yesterday, change("a")).afterRecorded(today, "a"))
    }

    @Test
    fun `寫點的時候又改過 記號不動`() {
        val mark = AssetStaleMark(today, change("b"))
        assertEquals(mark, mark.afterRecorded(today, "a"))
        assertEquals(mark, mark.afterRecorded(today, null))
    }

    @Test
    fun `跨過午夜才寫點 昨天的改動還是要提醒`() {
        assertEquals(today, AssetStaleMark(today, change("a")).afterRecorded(tomorrow, "a")?.from)
    }

    @Test
    fun `更新前留下的舊記號 當天的可以取消 以前的留著`() {
        assertNull(AssetStaleMark(today).afterRecorded(today, null))
        assertEquals(AssetStaleMark(yesterday), AssetStaleMark(yesterday).afterRecorded(today, null))
    }

    @Test
    fun `按重算後不再提醒`() {
        assertNull(AssetStaleMark(yesterday).afterRecompute(yesterday, today))
        assertNull(AssetStaleMark(yesterday, change("a", yesterday)).afterRecompute(yesterday, today))
    }

    @Test
    fun `按重算時今天的改動還沒寫進今天的點 改成從今天起等重寫`() {
        val mark = AssetStaleMark(yesterday, change("a")).afterRecompute(yesterday, today)
        assertEquals(AssetStaleMark(today, change("a")), mark)
        assertNull(mark?.afterRecorded(today, "a"))
    }

    @Test
    fun `清點的時候又改到更早的交易 提醒留著`() {
        val mark = AssetStaleMark(LocalDate(2026, 11, 1), change("b"))
        assertEquals(mark, mark.afterRecompute(yesterday, today))
    }
}
