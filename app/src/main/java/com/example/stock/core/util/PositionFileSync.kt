package com.example.stock.core.util

import com.example.stock.core.domain.positionfile.BuildPositionRowsUseCase
import com.example.stock.core.domain.positionfile.PositionFileAvailability
import com.example.stock.core.domain.positionfile.PositionFileFormatter
import com.example.stock.core.domain.positionfile.PositionFileSettingsRepository
import com.example.stock.core.domain.positionfile.PositionFileStore
import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.domain.repository.TransactionRepository
import java.time.Instant
import java.util.logging.Level
import java.util.logging.Logger
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock

/**
 * 讓雲端的部位檔跟設定一致（2026-12-28）：選了帳戶就寫那個帳戶的部位，沒選就把留在雲端的刪掉。
 *
 * 跟備份分開做：備份只用原本的 appdata 權限，這裡另外要 drive.file。
 * 沒同意權限、沒網路或寫入失敗都只回傳結果、不丟例外，備份照常。
 */
@Singleton
class PositionFileSync @Inject constructor(
    private val availability: PositionFileAvailability,
    private val positionFileSettings: PositionFileSettingsRepository,
    private val settingsRepository: SettingsRepository,
    private val transactionRepository: TransactionRepository,
    private val buildPositionRows: BuildPositionRowsUseCase,
    private val googleDriveManager: GoogleDriveManager,
    private val store: PositionFileStore,
    private val clock: Clock
) {
    // 背景自動備份和畫面操作可能同時發生：排隊做，後做的會讀到最新選的帳戶
    private val mutex = Mutex()

    /** @param accessToken 剛在畫面上取得的 drive.file 權杖；null 就自己要，需要使用者確認時略過 */
    suspend fun sync(accessToken: String? = null): PositionFileSyncResult = mutex.withLock {
        catching { syncLocked(accessToken) }
    }

    private suspend fun syncLocked(accessToken: String?): PositionFileSyncResult {
        if (!availability.enabled) return PositionFileSyncResult.Skipped

        val settings = positionFileSettings.settings.first()
        var accountId = settings.accountId
        if (accountId != null && transactionRepository.getAccountById(accountId) == null) {
            // 選的帳戶已經從 App 刪除：當作不上傳，雲端那份也要清掉
            positionFileSettings.clearDeletedAccount(accountId)
            accountId = null
        }

        return when {
            accountId != null -> write(accountId, accessToken)
            settings.remoteFileMayExist -> remove(accessToken)
            else -> PositionFileSyncResult.Skipped
        }
    }

    private suspend fun write(accountId: Long, givenToken: String?): PositionFileSyncResult =
        withToken(givenToken) { token ->
            val writtenAt = Instant.ofEpochMilli(clock.now().toEpochMilliseconds())
            val content = buildContent(accountId, writtenAt)
            positionFileSettings.markRemoteFileMayExist()
            store.write(token, accountId, content)
            positionFileSettings.markUpdated(accountId, writtenAt)
            PositionFileSyncResult.Updated
        }

    private suspend fun remove(givenToken: String?): PositionFileSyncResult {
        val result = catching {
            withToken(givenToken) { token ->
                store.delete(token)
                positionFileSettings.markRemoteFileRemoved()
                PositionFileSyncResult.Removed
            }
        }
        return if (result == PositionFileSyncResult.Removed) result else PositionFileSyncResult.RemovalPending
    }

    /** 拿到 drive.file 權杖才執行 */
    private suspend fun withToken(
        givenToken: String?,
        action: suspend (String) -> PositionFileSyncResult
    ): PositionFileSyncResult {
        val email = settingsRepository.googleDriveAccountFlow.first()?.email
            ?: return PositionFileSyncResult.NeedsPermission
        if (givenToken != null) return action(givenToken)
        return when (val auth = googleDriveManager.requestPositionFileAuthorization(email)) {
            is DriveAuthResult.Granted -> action(auth.accessToken)
            is DriveAuthResult.NeedsResolution -> PositionFileSyncResult.NeedsPermission
            is DriveAuthResult.Failed -> PositionFileSyncResult.Failed(auth.message)
        }
    }

    /** 除了取消以外的例外都變成 Failed，不能讓備份跟著失敗 */
    private suspend fun catching(block: suspend () -> PositionFileSyncResult): PositionFileSyncResult = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logger.log(Level.WARNING, "部位檔同步失敗", e)
        PositionFileSyncResult.Failed(e.message ?: e.javaClass.simpleName)
    }

    private suspend fun buildContent(accountId: Long, writtenAt: Instant): String {
        val transactions = transactionRepository.transactionsByAccount(accountId).first()
        val method = settingsRepository.costBasisMethodFlow.first()
        return withContext(Dispatchers.Default) {
            PositionFileFormatter.format(buildPositionRows(transactions, method), writtenAt)
        }
    }

    private companion object {
        // 和 DeleteAccountUseCase 一樣用 java.util.logging，單元測試才跑得起來（在手機上一樣會出現在 logcat）
        val logger: Logger = Logger.getLogger("PositionFileSync")
    }
}
