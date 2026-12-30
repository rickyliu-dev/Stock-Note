package com.example.stock.core.domain.stockmove

import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.domain.repository.TransactionRepository
import java.util.logging.Level
import java.util.logging.Logger
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

/** 確認視窗要顯示的內容 */
data class StockMovePreview(val plan: StockMovePlan, val notices: List<StockMoveNotice>)

/**
 * 把股票或單筆交易換到另一個帳戶，兩邊的現金維持不變（2026-12-30）。首頁多選和明細頁多選共用。
 * 要補哪些入金／出金見 [StockMovePlanner]；交易和補的現金紀錄在同一個資料庫 transaction 寫入。
 */
class MoveTransactionsUseCase @Inject constructor(
    private val repository: TransactionRepository,
    private val settingsRepository: SettingsRepository,
    private val planner: StockMovePlanner,
    private val hooks: Set<@JvmSuppressWildcards StockMoveHook>,
    private val clock: Clock
) {

    /** 算出會發生什麼事但不寫入；沒有東西可以移（帳戶一樣、帳戶不在、沒選到交易）時是 null */
    suspend fun preview(sourceId: Long, targetId: Long, select: (TransactionItem) -> Boolean): StockMovePreview? {
        val plan = plan(sourceId, targetId, select) ?: return null
        return StockMovePreview(plan, hooks.flatMap { noticesOf(it, plan) })
    }

    /** 只是多說明幾句，出錯就略過，不擋移動 */
    private suspend fun noticesOf(hook: StockMoveHook, plan: StockMovePlan): List<StockMoveNotice> = try {
        hook.noticesBefore(plan)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logger.log(Level.WARNING, "換帳戶的說明算不出來：${hook.javaClass.name}", e)
        emptyList()
    }

    /**
     * 重新讀一次再移，不用確認視窗打開時算的結果，免得中間交易改過。
     * @return 沒有東西可以移時是 [StockMoveResult.NOTHING]
     */
    suspend operator fun invoke(sourceId: Long, targetId: Long, select: (TransactionItem) -> Boolean): StockMoveResult =
        // 核心寫完、hook 還沒跑就被取消的話，季結算會把移動看成賺賠，所以一旦開始就做完
        withContext(NonCancellable) {
            val plan = plan(sourceId, targetId, select) ?: return@withContext StockMoveResult.NOTHING
            val cashChanges = plan.stocks.flatMap { listOf(it.sourceCash, it.targetCash) }
            val addedIds = repository.applyStockMove(
                updates = plan.moved + cashChanges.flatMap { it.updated },
                inserts = cashChanges.flatMap { it.added },
                deleteIds = cashChanges.flatMap { it.deletedIds }
            ).iterator()
            val record = StockMoveRecord(
                date = plan.date,
                sourceAccountId = sourceId,
                targetAccountId = targetId,
                items = plan.stocks.map { stock ->
                    val cash = listOf(stock.sourceCash, stock.targetCash)
                    StockMoveRecord.Item(
                        symbol = stock.symbol,
                        name = stock.name,
                        transactionIds = stock.transactionIds,
                        valueOut = stock.valueOut,
                        valueIn = stock.valueIn,
                        // 順序和上面 inserts 一樣：逐檔、先來源再目標
                        cashEntryIds = cash.flatMap { change -> change.added.map { addedIds.next() } + change.updated.map { it.id } }
                    )
                }
            )
            if (record.items.isEmpty() || notifyHooks(record)) StockMoveResult.MOVED else StockMoveResult.MOVED_WITHOUT_RECORD
        }

    private suspend fun plan(sourceId: Long, targetId: Long, select: (TransactionItem) -> Boolean): StockMovePlan? {
        if (sourceId == targetId) return null
        val source = repository.getAccountById(sourceId) ?: return null
        val target = repository.getAccountById(targetId) ?: return null
        val sourceTransactions = repository.transactionsByAccount(sourceId).first()
        val movingIds = sourceTransactions.filter(select).map { it.id }.toSet()
        if (movingIds.isEmpty()) return null
        val targetTransactions = repository.transactionsByAccount(targetId).first()
        val quotes = repository.getPriceCache()
        val method = settingsRepository.costBasisMethodFlow.first()
        return withContext(Dispatchers.Default) {
            planner.plan(
                date = clock.todayIn(TimeZone.currentSystemDefault()),
                source = source,
                sourceTransactions = sourceTransactions,
                target = target,
                targetTransactions = targetTransactions,
                movingIds = movingIds,
                quotes = quotes,
                method = method
            )
        }
    }

    /** @return 全部都記好了 */
    private suspend fun notifyHooks(record: StockMoveRecord): Boolean {
        var succeeded = true
        for (hook in hooks) {
            try {
                hook.onMoved(record)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.log(Level.WARNING, "換帳戶後的紀錄失敗：${hook.javaClass.name}", e)
                succeeded = false
            }
        }
        return succeeded
    }

    private companion object {
        val logger: Logger = Logger.getLogger("MoveTransactions")
    }
}

enum class StockMoveResult {
    NOTHING,
    MOVED,

    /** 股票和現金都移好了，但 flavor 的紀錄（季結算用的市值）沒存進去，要告訴使用者 */
    MOVED_WITHOUT_RECORD
}
