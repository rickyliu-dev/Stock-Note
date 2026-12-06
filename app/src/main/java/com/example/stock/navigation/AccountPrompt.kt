package com.example.stock.navigation

import androidx.compose.runtime.Composable

/**
 * 首頁「進入帳戶時」的插入點（卡 41）：打開 App 或切換帳戶後，首頁會對目前帳戶呼叫每一個 [Content]，
 * 由 flavor 決定要不要顯示對話框（例如 personal 的季結算到期詢問）。
 * 核心不能 import flavor 的類別，所以由各 flavor 用 Hilt @IntoSet 提供；
 * 沒有提供時（例如 basic）會注入空集合，見 AccountPromptModule。做法同 FeatureEntry。
 */
interface AccountPrompt {

    /**
     * 首頁讀完目前帳戶後才會呼叫；切換帳戶時 [accountId] 會改變。
     * @param onNavigate 導到某個路由（例如 flavor 自己註冊的畫面）
     */
    @Composable
    fun Content(accountId: Long, onNavigate: (String) -> Unit)
}
