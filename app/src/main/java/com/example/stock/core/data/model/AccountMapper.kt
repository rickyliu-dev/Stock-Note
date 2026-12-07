package com.example.stock.core.data.model

import com.example.stock.core.domain.model.Account

/** AccountEntity（資料表）↔ Account（業務模型），欄位一對一（雜項 26） */
object AccountMapper {

    fun toDomain(entity: AccountEntity): Account = Account(
        id = entity.id,
        name = entity.name,
        currency = entity.currency,
        initialBalance = entity.initialBalance,
        note = entity.note,
        isCashManagementEnabled = entity.isCashManagementEnabled
    )

    fun toEntity(account: Account): AccountEntity = AccountEntity(
        id = account.id,
        name = account.name,
        currency = account.currency,
        initialBalance = account.initialBalance,
        note = account.note,
        isCashManagementEnabled = account.isCashManagementEnabled
    )
}
