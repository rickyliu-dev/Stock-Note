package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.repository.CoreCashTransferWriter
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

/**
 * 假的核心寫入介面（卡 56）。有給 [spot] 時，寫入／修改／刪除會同步改那個帳戶的現金餘額
 * （期貨出金 = 核心入金 → 現金增加；期貨入金 = 核心出金 → 現金減少），模擬核心重算現金。
 */
class FakeCoreCashTransferWriter(private val spot: FakeSpotHoldingsSource? = null) : CoreCashTransferWriter {

    data class Entry(
        val accountId: Long,
        val date: LocalDate,
        val direction: FuturesCashTransferDirection,
        val amount: Long,
        val note: String
    )

    val entries = MutableStateFlow<Map<Long, Entry>>(emptyMap())
    var failOnInsert = false
    private var nextId = 100L

    override suspend fun insert(
        accountId: Long,
        date: LocalDate,
        direction: FuturesCashTransferDirection,
        amount: Long,
        note: String
    ): Long {
        if (failOnInsert) throw IllegalStateException("核心寫入失敗")
        val id = nextId++
        val entry = Entry(accountId, date, direction, amount, note)
        entries.value = entries.value + (id to entry)
        applyCash(entry, +1)
        return id
    }

    override suspend fun update(
        coreTransactionId: Long,
        accountId: Long,
        date: LocalDate,
        direction: FuturesCashTransferDirection,
        amount: Long,
        note: String
    ): Boolean {
        val old = entries.value[coreTransactionId] ?: return false
        val entry = Entry(accountId, date, direction, amount, note)
        applyCash(old, -1)
        entries.value = entries.value + (coreTransactionId to entry)
        applyCash(entry, +1)
        return true
    }

    override suspend fun delete(coreTransactionId: Long) {
        val old = entries.value[coreTransactionId] ?: return
        entries.value = entries.value - coreTransactionId
        applyCash(old, -1)
    }

    override fun observeExistingTransactionIds(): Flow<Set<Long>> = entries.map { it.keys }

    private fun applyCash(entry: Entry, sign: Int) {
        val source = spot ?: return
        val delta = when (entry.direction) {
            FuturesCashTransferDirection.WITHDRAW -> entry.amount
            FuturesCashTransferDirection.DEPOSIT -> -entry.amount
        } * sign
        val current = source.cashBalances.value[entry.accountId] ?: BigDecimal.ZERO
        source.cashBalances.value = source.cashBalances.value + (entry.accountId to current.add(BigDecimal(delta)))
    }
}
