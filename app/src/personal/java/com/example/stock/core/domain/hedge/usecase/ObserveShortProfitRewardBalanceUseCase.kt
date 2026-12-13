package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.repository.FuturesCashTransferRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * 獎勵帳戶餘額（說明書 v0.11）：所有空單取利出金拆出來的獎勵合計。
 * 這筆錢不在任何核心現金帳戶裡，所以不算進備用金池、可買現貨，也不算進核心的資產總額。
 * 還沒有「花掉」的紀錄，餘額只會累加；之後要記花費時再從這裡扣。
 */
class ObserveShortProfitRewardBalanceUseCase @Inject constructor(
    private val transferRepository: FuturesCashTransferRepository
) {

    operator fun invoke(): Flow<Long> =
        transferRepository.observeAll()
            .map { transfers -> transfers.sumOf { it.rewardAmount } }
            .distinctUntilChanged()
}
