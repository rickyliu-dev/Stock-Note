package com.example.stock.core.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.util.logging.Level
import java.util.logging.Logger
import javax.inject.Inject

/**
 * 刪除帳戶：先刪核心的帳戶（交易等資料靠外鍵一併刪除），成功後逐一通知所有 AccountDeletionHook。
 *
 * - 整段在 NonCancellable 裡執行：呼叫端（例如 ViewModel）在中途被取消時，核心已經刪了、hook 卻沒跑，
 *   就會留下孤兒資料，所以一旦開始就做完。
 * - hook 失敗時只記 log、不擋核心的刪除，也不影響其他 hook：
 *   留下來的是對應不到帳戶的孤兒資料，查詢都以存在的帳戶為準，不會影響計算。
 */
class DeleteAccountUseCase @Inject constructor(
    private val accountRemover: AccountRemover,
    private val hooks: Set<@JvmSuppressWildcards AccountDeletionHook>
) {

    suspend operator fun invoke(accountId: Long) = withContext(NonCancellable) {
        // 核心刪除失敗會直接丟出例外，這時不通知 hook
        accountRemover.removeAccount(accountId)

        for (hook in hooks) {
            try {
                hook.onAccountDeleted(accountId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // domain 層不 import Android，所以用 java.util.logging（在手機上一樣會出現在 logcat）
                logger.log(Level.WARNING, "帳戶 $accountId 刪除後的清理失敗：${hook.javaClass.name}", e)
            }
        }
    }

    private companion object {
        val logger: Logger = Logger.getLogger("DeleteAccount")
    }
}
