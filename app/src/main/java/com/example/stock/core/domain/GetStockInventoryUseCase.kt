package com.example.stock.core.domain

import com.example.stock.core.domain.lot.LotMatcher
import com.example.stock.core.domain.lot.boardLotShares
import com.example.stock.core.domain.lot.consumeDayTradeFirst
import com.example.stock.core.domain.lot.OpenLot
import com.example.stock.core.domain.model.LotProfit
import com.example.stock.core.domain.model.MarketConstants
import com.example.stock.core.domain.quote.StockQuote
import com.example.stock.core.domain.model.CostBasisMethod
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.domain.model.StockPosition
import kotlinx.datetime.LocalDate
import javax.inject.Inject

/**
 * 負責計算股票庫存與損益的 UseCase (統一演算法核心)
 */
class GetStockInventoryUseCase @Inject constructor(
    private val financialCalculator: FinancialCalculator
) {

    data class Result(
        val positions: Map<String, StockPosition>,
        val totalRealizedProfit: Double,
        val totalCashFlow: Double, // 帳戶現金流 (有調整時只計算最後一次調整之後的部分)
        val cashResetBalance: Double?, // 最後一次「調整」設定的餘額，沒有調整則為 null
        val portfolioUnrealizedProfit: Double,
        val portfolioDailyProfit: Double
    ) {
        // 現金餘額：有調整時以調整後的餘額為起點，否則以帳戶初始餘額為起點
        fun cashBalance(initialBalance: Double): Double =
            (cashResetBalance ?: initialBalance) + totalCashFlow
    }

    operator fun invoke(
        allTransactions: List<TransactionItem>,
        quotes: Map<String, StockQuote> = emptyMap(),
        settings: SettingsRepository.TwSettings = SettingsRepository.TwSettings(),
        method: CostBasisMethod = CostBasisMethod.AVERAGE_COST
    ): Result = evaluate(calculateBase(allTransactions, method), quotes, settings)

    /**
     * 1. 基礎庫存與已實現損益計算 (只依交易紀錄，與股價無關)
     * 結果可快取，股價更新時直接重用，不必重算整份交易紀錄
     */
    fun calculateBase(
        allTransactions: List<TransactionItem>,
        method: CostBasisMethod = CostBasisMethod.AVERAGE_COST,
        flooredCashStart: Double = 0.0
    ): BaseCalculation = calculateBaseInventory(allTransactions, method, flooredCashStart)

    /**
     * 2. 套用股價與設定，計算市值、未實現損益與今日損益
     */
    fun evaluate(
        baseData: BaseCalculation,
        quotes: Map<String, StockQuote> = emptyMap(),
        settings: SettingsRepository.TwSettings = SettingsRepository.TwSettings()
    ): Result {
        var portfolioUnrealized = 0.0
        var portfolioDaily = 0.0

        val positions = baseData.inventoryMap.mapValues { (symbol, data) ->
            val quote = quotes[symbol]
            val quotedPrice = quote?.currentPrice?.takeIf { it > 0.0 }
            val currentPrice = quotedPrice
                ?: if (data.shares > 0) data.totalCost / data.shares else 0.0
            val change = if (quotedPrice != null) quote?.change ?: 0.0 else 0.0
            val yesterdayPrice = currentPrice - change
            
            val shares = data.shares
            val totalCost = data.totalCost

            // 1. 計算市值與昨日總額
            val marketValue = shares * currentPrice
            val yesterdayGrossValue = shares * yesterdayPrice

            // 2. 計算預扣後的淨市值 (供 StockPosition 參考，並連動損益計算)
            val netMarketValue = if (settings.showPreDeduct && shares > 0) {
                netSellValue(symbol, marketValue, settings)
            } else {
                marketValue
            }

            val yesterdayNetValue = if (settings.showPreDeduct && shares > 0) {
                netSellValue(symbol, yesterdayGrossValue, settings)
            } else {
                yesterdayGrossValue
            }

            // 3. 損益計算 (若開啟預扣則使用淨值)
            val unrealized = if (shares > 0) netMarketValue - totalCost else 0.0
            val daily = if (shares > 0) netMarketValue - yesterdayNetValue else 0.0
            
            portfolioUnrealized += unrealized
            portfolioDaily += daily

            // 4. 每筆買入的預估損益 (像券商一樣一定扣賣出手續費與稅，不看預扣開關)；沒有報價時不算
            val lotProfits = if (quotedPrice != null) {
                baseData.openLots[symbol].orEmpty().associate { lot ->
                    lot.buyId to estimateLotProfit(symbol, lot, quotedPrice, settings)
                }
            } else {
                emptyMap()
            }

            StockPosition(
                symbol = symbol,
                name = data.name,
                shares = shares,
                // 平均成本計算
                avgCost = if (shares > 0) totalCost / shares else 0.0,
                totalCost = totalCost,
                totalBuyAmount = data.totalBuyAmount,
                totalSellAmount = data.totalSellAmount,
                buyShares = data.buyShares,
                sellShares = data.sellShares,
                dividendAmount = data.dividendAmount,
                // 純買入平均價
                avgBuyPrice = if (data.buyShares > 0) data.pureBuyTotal / data.buyShares else 0.0,
                currentPrice = currentPrice,
                yesterdayPrice = yesterdayPrice,
                marketValue = marketValue,
                netMarketValue = netMarketValue,
                yesterdayNetValue = yesterdayNetValue,
                unrealizedProfit = unrealized,
                realizedProfit = data.realizedProfit, // 這裡僅代表賣出產生的已實現損益
                dailyProfit = daily,
                totalProfit = unrealized + data.realizedProfit + data.dividendAmount, // 這是全含的總計 (供參考)
                lotProfits = lotProfits,
                openLots = baseData.openLots[symbol].orEmpty()
            )
        }

        val finalTotalRealized = positions.values.sumOf { it.realizedProfit }

        return Result(
            positions = positions,
            totalRealizedProfit = finalTotalRealized,
            totalCashFlow = baseData.totalCashFlow,
            cashResetBalance = baseData.cashResetBalance,
            portfolioUnrealizedProfit = portfolioUnrealized,
            portfolioDailyProfit = portfolioDaily
        )
    }

    /** 市值扣掉預估賣出手續費與證交稅後的淨額 */
    private fun netSellValue(symbol: String, grossValue: Double, settings: SettingsRepository.TwSettings): Double {
        val estFee = financialCalculator.calculateFee(
            subtotal = grossValue,
            feeRate = settings.feeRate.toDoubleOrNull() ?: MarketConstants.Taiwan.DEFAULT_FEE_RATE.toDouble(),
            discount = settings.discount.toDoubleOrNull() ?: MarketConstants.Taiwan.DISCOUNT.toDouble(),
            minFee = settings.minFee.toDoubleOrNull() ?: MarketConstants.Taiwan.DEFAULT_MIN_FEE.toDouble()
        )
        val estTax = financialCalculator.calculateTax(grossValue, financialCalculator.isTaiwanEtf(symbol))
        return grossValue - estFee - estTax
    }

    /** 單筆買入的預估損益：現價 × 剩餘股數 − 賣出手續費 − 證交稅 − 剩餘成本 (每筆各自套最低手續費，跟券商一樣) */
    private fun estimateLotProfit(
        symbol: String,
        lot: OpenLot,
        price: Double,
        settings: SettingsRepository.TwSettings
    ): LotProfit {
        val net = netSellValue(symbol, price * lot.shares, settings)
        return LotProfit(
            buyId = lot.buyId,
            remainingShares = lot.shares,
            remainingCost = lot.cost,
            profit = net - lot.cost
        )
    }

    data class BaseCalculation(
        val inventoryMap: Map<String, SymbolData>,
        val realizedProfit: Double,
        val totalCashDividend: Double,
        val totalCashFlow: Double,
        val cashResetBalance: Double?,
        // 從 flooredCashStart 往前加減現金流、每天結束時不低於 0 的現金 (調整會直接設成調整後餘額)
        // 資產走勢在第一次調整前用它：買股錢不夠時當作新轉進去的錢，不算成負數 (2026-12-18 使用者決定)
        val flooredCashBalance: Double = 0.0,
        // 每一筆產生已實現損益的交易 (依日期排序)，供年度報表使用
        val realizedEvents: List<RealizedEvent> = emptyList(),
        // 股票相關的現金流 (買進為負，賣出、股息、減資退款為正)，供 XIRR 使用
        val investmentFlows: List<InvestmentFlow> = emptyList(),
        // 每檔股票還在手上的買入批次 (依沖銷方式扣過賣出)，供每筆預估損益使用
        val openLots: Map<String, List<OpenLot>> = emptyMap()
    )

    data class InvestmentFlow(
        val date: LocalDate,
        val symbol: String,
        val amount: Double
    )

    /**
     * 單筆已實現損益：賣出，或減資退還現金超過剩餘成本的部分
     * proceeds 為實收淨額，cost 為對應的成本，profit = proceeds - cost
     */
    data class RealizedEvent(
        val date: LocalDate,
        val type: TransactionType,
        val symbol: String,
        val name: String,
        val shares: Double,
        val proceeds: Double,
        val cost: Double,
        val profit: Double
    )

    data class SymbolData(
        val name: String,
        val shares: Double,
        val totalCost: Double,
        val totalBuyAmount: Double,
        val totalSellAmount: Double,
        val buyShares: Double,
        val sellShares: Double,
        val dividendAmount: Double,
        val pureBuyTotal: Double,
        val realizedProfit: Double
    )

    private fun calculateBaseInventory(
        allTransactions: List<TransactionItem>,
        method: CostBasisMethod,
        flooredCashStart: Double
    ): BaseCalculation {
        val symbolDataMap = mutableMapOf<String, SymbolState>()
        var totalCashDividend = 0.0
        var totalRealizedProfit = 0.0
        var totalCashFlow = 0.0
        var cashResetBalance: Double? = null
        val realizedEvents = mutableListOf<RealizedEvent>()
        val investmentFlows = mutableListOf<InvestmentFlow>()

        val sortedByDate = allTransactions.sortedWith(compareBy<TransactionItem> { it.date }.thenBy { it.id })
        // 先進先出：同一天同一檔的賣出排到當天買入後面，現沖 (先賣後買) 才配得到當天的買入
        val sortedTransactions = if (method == CostBasisMethod.FIFO) {
            sellsAfterSameDayBuys(sortedByDate)
        } else {
            sortedByDate
        }

        // 不低於 0 的現金：每筆交易開頭補上前一筆的現金流變化，換日時把負數拉回 0 (同一天先賣後買不會被提早拉回)
        var flooredCash = flooredCashStart
        var flowApplied = 0.0
        var flooredDate: LocalDate? = null

        for (trade in sortedTransactions) {
            flooredCash += totalCashFlow - flowApplied
            flowApplied = totalCashFlow
            if (flooredDate != null && trade.date != flooredDate) flooredCash = maxOf(0.0, flooredCash)
            flooredDate = trade.date

            // 現金交易只影響現金流，不建立持股項目
            when (trade.type) {
                TransactionType.DEPOSIT -> { totalCashFlow += trade.total; continue }
                TransactionType.WITHDRAW -> { totalCashFlow -= trade.total; continue }
                TransactionType.ADJUSTMENT -> {
                    // 調整：餘額直接設為輸入的金額，之前的現金流不再計入
                    cashResetBalance = trade.total
                    totalCashFlow = 0.0
                    flooredCash = trade.total
                    flowApplied = 0.0
                    continue
                }
                else -> {}
            }

            val state = symbolDataMap.getOrPut(trade.symbol) { SymbolState(trade.name) }

            when (trade.type) {
                TransactionType.DEPOSIT, TransactionType.WITHDRAW, TransactionType.ADJUSTMENT -> {}
                TransactionType.DIVIDEND -> {
                    // 使用 trade.total (淨額) 而非 trade.dividend (毛額)，以確保扣除匯費後與實際入帳金額一致
                    val netDividend = trade.total
                    state.dividendAmount += netDividend
                    totalCashDividend += netDividend
                    totalCashFlow += netDividend
                    investmentFlows += InvestmentFlow(trade.date, trade.symbol, netDividend)
                }
                TransactionType.BUY -> {
                    val totalPay = (trade.price * trade.shares) + trade.fee
                    state.shares += trade.shares
                    state.totalCostPool += totalPay
                    state.totalBuyAmount += totalPay
                    state.buyShares += trade.shares
                    state.pureBuyTotal += (trade.price * trade.shares)
                    totalCashFlow -= totalPay
                    investmentFlows += InvestmentFlow(trade.date, trade.symbol, -totalPay)
                    
                    if (trade.shares > 0) {
                        state.lots.add(OpenLot(trade.id, trade.shares.toDouble(), totalPay / trade.shares))
                        // 整張的部分當天可以拿來現沖，零股不行
                        state.dayTradeCapacity(trade.date)[trade.id] = boardLotShares(trade.shares.toDouble())
                    }
                }
                TransactionType.SELL -> {
                    val isEtf = financialCalculator.isTaiwanEtf(trade.symbol)
                    val subtotal = trade.price * trade.shares
                    // 優先使用交易紀錄中儲存的稅金，若為 0 (舊資料) 則依目前公式補算
                    val tax = if (trade.tax > 0) trade.tax else financialCalculator.calculateTax(subtotal, isEtf)
                    val sellNetRevenue = subtotal - trade.fee - tax
                    val actualSoldShares = minOf(state.shares, trade.shares.toDouble())
                    
                    if (actualSoldShares > 0) {
                        // 依沖銷方式扣掉批次；平均成本法的成本仍用成本池計算，數字和改版前完全一樣
                        // 先進先出另加現沖規則：同一天整張的買賣先互相抵銷，剩下 (含零股) 才照先進先出扣
                        val lotCost = if (method == CostBasisMethod.FIFO) {
                            consumeDayTradeFirst(
                                lots = state.lots,
                                sharesToSell = actualSoldShares,
                                dayTradeLimit = boardLotShares(trade.shares.toDouble()),
                                dayTradeCapacity = state.dayTradeCapacity(trade.date)
                            )
                        } else {
                            LotMatcher.of(method).consume(state.lots, actualSoldShares)
                        }
                        val costOfGoodsSold = if (method == CostBasisMethod.AVERAGE_COST) {
                            (state.totalCostPool / state.shares) * actualSoldShares
                        } else {
                            lotCost
                        }
                        
                        val profit = sellNetRevenue - costOfGoodsSold
                        state.realizedProfit += profit
                        totalRealizedProfit += profit
                        realizedEvents += RealizedEvent(
                            trade.date, trade.type, trade.symbol, state.name,
                            actualSoldShares, sellNetRevenue, costOfGoodsSold, profit
                        )
                        
                        state.shares -= actualSoldShares
                        state.totalCostPool -= costOfGoodsSold
                        state.totalSellAmount += sellNetRevenue
                        state.sellShares += actualSoldShares
                        totalCashFlow += sellNetRevenue
                        investmentFlows += InvestmentFlow(trade.date, trade.symbol, sellNetRevenue)
                    }
                }
                TransactionType.STOCK_DIVIDEND, TransactionType.SPLIT -> {
                    val oldShares = state.shares
                    state.shares += trade.shares
                    if (oldShares > 0) {
                        val ratio = state.shares / oldShares
                        for (i in state.lots.indices) {
                            val lot = state.lots[i]
                            state.lots[i] = lot.copy(shares = lot.shares * ratio, unitCost = lot.unitCost / ratio)
                        }
                    }
                    // 股票股利不增加 pureBuyTotal，因為是無償配股
                    if (trade.type == TransactionType.STOCK_DIVIDEND) {
                        // Keep current pureBuyTotal
                    } else {
                        // 分割通常也不涉及現金支出
                    }
                }
                TransactionType.CAPITAL_REDUCTION -> {
                    val oldShares = state.shares
                    state.shares += trade.shares // trade.shares 為負數，代表減少股數
                    val cashReturned = trade.total // 退還的現金總額

                    // 每筆買入按股數沖減成本；某筆每股退款超過它的每股成本時，那筆成本只扣到 0
                    val lotCostBefore = state.lots.sumOf { it.cost }
                    if (oldShares > 0) {
                        val ratio = state.shares / oldShares
                        val cashPerOldShare = cashReturned / oldShares
                        for (i in state.lots.indices) {
                            val lot = state.lots[i]
                            val newS = lot.shares * ratio
                            val costReduction = lot.shares * cashPerOldShare
                            state.lots[i] = lot.copy(
                                shares = newS,
                                unitCost = if (newS > 0) maxOf(0.0, (lot.cost - costReduction) / newS) else 0.0
                            )
                        }
                    }
                    val lotCostAfter = state.lots.sumOf { it.cost }

                    // 退還現金超過成本的部分視為「已實現損益」
                    // 平均成本法看整檔的成本池；先進先出／後進先出看每一筆，某筆被扣到 0 的超出部分也算已實現
                    val costReduced = if (method == CostBasisMethod.AVERAGE_COST) {
                        minOf(cashReturned, state.totalCostPool)
                    } else {
                        lotCostBefore - lotCostAfter
                    }
                    val excess = cashReturned - costReduced
                    if (excess > 0.000001) {
                        state.realizedProfit += excess
                        totalRealizedProfit += excess
                        realizedEvents += RealizedEvent(
                            trade.date, trade.type, trade.symbol, state.name,
                            0.0, cashReturned, costReduced, excess
                        )
                    }
                    state.totalCostPool = maxOf(0.0, state.totalCostPool - costReduced)

                    // 平均成本法的成本池可能比每筆加總少 (有某筆被扣到 0)，差額按各筆剩餘成本比例攤掉，讓每筆加總等於成本池
                    if (method == CostBasisMethod.AVERAGE_COST && lotCostAfter > state.totalCostPool + 0.000001) {
                        val keep = if (lotCostAfter > 0) state.totalCostPool / lotCostAfter else 0.0
                        for (i in state.lots.indices) {
                            val lot = state.lots[i]
                            state.lots[i] = lot.copy(unitCost = lot.unitCost * keep)
                        }
                    }

                    totalCashFlow += cashReturned
                    investmentFlows += InvestmentFlow(trade.date, trade.symbol, cashReturned)
                }
            }
        }

        flooredCash = maxOf(0.0, flooredCash + totalCashFlow - flowApplied)

        return BaseCalculation(
            inventoryMap = symbolDataMap.mapValues { (_, s) ->
                SymbolData(s.name, s.shares, s.totalCostPool, s.totalBuyAmount, s.totalSellAmount, s.buyShares, s.sellShares, s.dividendAmount, s.pureBuyTotal, s.realizedProfit)
            },
            realizedProfit = totalRealizedProfit,
            totalCashDividend = totalCashDividend,
            totalCashFlow = totalCashFlow,
            cashResetBalance = cashResetBalance,
            flooredCashBalance = flooredCash,
            realizedEvents = realizedEvents,
            investmentFlows = investmentFlows,
            openLots = symbolDataMap
                .mapValues { (_, s) ->
                    val lots = s.lots.filter { it.shares > 1e-9 }
                    // 平均成本法：每筆的每股成本都用平均成本，跟上方的平均成本一致
                    if (method == CostBasisMethod.AVERAGE_COST && s.shares > 0) {
                        val avgCost = s.totalCostPool / s.shares
                        lots.map { it.copy(unitCost = avgCost) }
                    } else {
                        lots
                    }
                }
                .filterValues { it.isNotEmpty() }
        )
    }

    private class SymbolState(val name: String) {
        var shares = 0.0
        var totalCostPool = 0.0
        var totalBuyAmount = 0.0
        var totalSellAmount = 0.0
        var buyShares = 0.0
        var sellShares = 0.0
        var dividendAmount = 0.0
        var pureBuyTotal = 0.0
        var realizedProfit = 0.0
        // 還在手上的買入批次：所有沖銷方式都記，平均成本法只拿來顯示每筆預估損益
        val lots = mutableListOf<OpenLot>()
        // 先進先出現沖用：當天每筆買入還能現沖的股數 (只有整張的部分)，換日就清掉
        private var dayTradeDate: LocalDate? = null
        private val dayTradeCapacityMap = mutableMapOf<Long, Double>()

        fun dayTradeCapacity(date: LocalDate): MutableMap<Long, Double> {
            if (dayTradeDate != date) {
                dayTradeCapacityMap.clear()
                dayTradeDate = date
            }
            return dayTradeCapacityMap
        }
    }

    /**
     * 同一天、同一檔股票的賣出如果排在當天某筆買入前面 (先賣後買)，就移到當天最後一筆買入後面
     * 這樣當天的買賣能先互相抵銷 (相同數量算現沖)，跟輸入的先後順序無關；其他交易的順序不動
     */
    private fun sellsAfterSameDayBuys(sorted: List<TransactionItem>): List<TransactionItem> {
        val result = ArrayList<TransactionItem>(sorted.size)
        // 已依日期排序，所以每一天的交易是連續的
        sorted.groupBy { it.date }.values.forEach { day ->
            val lastBuyIndex = mutableMapOf<String, Int>()
            day.forEachIndexed { i, t ->
                if (t.type == TransactionType.BUY) {
                    lastBuyIndex[t.symbol] = i
                }
            }
            val held = mutableMapOf<String, MutableList<TransactionItem>>()
            day.forEachIndexed { i, t ->
                val last = lastBuyIndex[t.symbol]
                if (t.type == TransactionType.SELL && last != null && i < last) {
                    held.getOrPut(t.symbol) { mutableListOf() }.add(t)
                } else {
                    result.add(t)
                    if (t.type == TransactionType.BUY && i == last) {
                        held.remove(t.symbol)?.let { result.addAll(it) }
                    }
                }
            }
        }
        return result
    }
}
