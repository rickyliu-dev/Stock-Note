package com.example.stock.core.domain.swing.model

/** 核心的一個帳戶（季結算選波段帳戶用） */
data class SwingAccount(
    val id: Long,
    val name: String,
    val currency: String,
    val cashManagementEnabled: Boolean
) {
    /** 只有新台幣、有開現金管理的帳戶能當波段帳戶（季末現金 F 才有意義） */
    val canBeSwingAccount: Boolean get() = currency == "TWD" && cashManagementEnabled
}
