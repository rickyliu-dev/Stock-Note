package com.example.stock.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AccountProfitModesTest {

    @Test
    fun `沒有任何紀錄時每個帳戶都是累積損益`() {
        assertEquals(true, AccountProfitModes().isCumulative(1L))
    }

    @Test
    fun `切換過的帳戶用自己的 其他帳戶用預設`() {
        val modes = AccountProfitModes(default = false, byAccount = mapOf(2L to true))

        assertEquals(false, modes.isCumulative(1L))
        assertEquals(true, modes.isCumulative(2L))
    }
}
