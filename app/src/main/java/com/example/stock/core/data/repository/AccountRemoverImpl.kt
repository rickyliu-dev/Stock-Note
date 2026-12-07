package com.example.stock.core.data.repository

import com.example.stock.core.domain.AccountRemover
import javax.inject.Inject
import com.example.stock.core.domain.repository.TransactionRepository

/** 用既有的 TransactionRepository 刪除帳戶（先依 id 取出帳戶，再用原本的 deleteAccount） */
class AccountRemoverImpl @Inject constructor(
    private val transactionRepository: TransactionRepository
) : AccountRemover {

    override suspend fun removeAccount(accountId: Long) {
        transactionRepository.getAccountById(accountId)?.let { transactionRepository.deleteAccount(it) }
    }
}
