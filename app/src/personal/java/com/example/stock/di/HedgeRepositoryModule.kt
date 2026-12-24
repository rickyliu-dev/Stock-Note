package com.example.stock.di

import com.example.stock.core.data.hedge.CoreCashTransferWriterImpl
import com.example.stock.core.data.hedge.CoreSpotBuyWriterImpl
import com.example.stock.core.data.hedge.CoreSpotHoldingsSource
import com.example.stock.core.data.hedge.CoreSpotQuoteRefresher
import com.example.stock.core.data.hedge.CoreTotalAssetFlowSource
import com.example.stock.core.data.hedge.TotalAssetDisplayPreferencesImpl
import com.example.stock.core.data.hedge.FuturesCashTransferRepositoryImpl
import com.example.stock.core.data.hedge.FuturesContractSpecRepositoryImpl
import com.example.stock.core.data.hedge.FuturesDisplayPreferencesImpl
import com.example.stock.core.data.hedge.FuturesManualPriceRepositoryImpl
import com.example.stock.core.data.hedge.FuturesPositionRepositoryImpl
import com.example.stock.core.data.hedge.FuturesQuoteRepositoryImpl
import com.example.stock.core.data.hedge.HedgeAccountDeletionHook
import com.example.stock.core.data.hedge.HedgeCashAccountConfigRepositoryImpl
import com.example.stock.core.data.hedge.HedgeCashBalanceRepositoryImpl
import com.example.stock.core.data.hedge.HedgeQuoteRefreshHook
import com.example.stock.core.data.hedge.TotalAssetRepositoryImpl
import com.example.stock.core.data.hedge.DebtRepositoryImpl
import com.example.stock.core.data.hedge.PledgeAlertPreferencesImpl
import com.example.stock.core.data.hedge.PledgeCompanyRepositoryImpl
import com.example.stock.core.data.hedge.OtherAssetRepositoryImpl
import com.example.stock.core.domain.debt.DebtRepository
import com.example.stock.core.domain.debt.PledgeAlertPreferences
import com.example.stock.core.domain.debt.PledgeCompanyRepository
import com.example.stock.core.domain.totalasset.OtherAssetRepository
import com.example.stock.core.domain.totalasset.TotalAssetDisplayPreferences
import com.example.stock.core.domain.totalasset.TotalAssetFlowSource
import com.example.stock.core.domain.totalasset.TotalAssetRepository
import com.example.stock.core.data.hedge.HedgeRatioPresetRepositoryImpl
import com.example.stock.core.data.hedge.HedgeWithdrawPresetRepositoryImpl
import com.example.stock.core.data.hedge.HedgeRulesRepositoryImpl
import com.example.stock.core.data.hedge.HedgeSnapshotRepositoryImpl
import com.example.stock.core.data.hedge.MarginRecordRepositoryImpl
import com.example.stock.core.data.hedge.OptionIncomeTransferRepositoryImpl
import com.example.stock.core.data.hedge.OptionReserveClearRepositoryImpl
import com.example.stock.core.data.hedge.OptionRentConfigRepositoryImpl
import com.example.stock.core.data.hedge.OptionSpreadRepositoryImpl
import com.example.stock.core.data.hedge.RebalanceRecordRepositoryImpl
import com.example.stock.core.data.hedge.SystemHedgeClock
import com.example.stock.core.data.hedge.TaiexIndexRepositoryImpl
import com.example.stock.core.data.hedge.TaifexFuturesMarginFetcher
import com.example.stock.core.data.hedge.TaifexFuturesMisFetcher
import com.example.stock.core.data.hedge.TaifexFuturesQuoteFetcher
import com.example.stock.core.domain.AccountDeletionHook
import com.example.stock.core.domain.QuoteRefreshHook
import com.example.stock.core.domain.hedge.repository.CoreCashTransferWriter
import com.example.stock.core.domain.hedge.repository.CoreSpotBuyWriter
import com.example.stock.core.domain.hedge.repository.FuturesCashTransferRepository
import com.example.stock.core.domain.hedge.repository.FuturesContractSpecRepository
import com.example.stock.core.domain.hedge.repository.FuturesDisplayPreferences
import com.example.stock.core.domain.hedge.repository.FuturesManualPriceRepository
import com.example.stock.core.domain.hedge.repository.FuturesMarginFetcher
import com.example.stock.core.domain.hedge.repository.FuturesMisFetcher
import com.example.stock.core.domain.hedge.repository.FuturesPositionRepository
import com.example.stock.core.domain.hedge.repository.FuturesQuoteFetcher
import com.example.stock.core.domain.hedge.repository.FuturesQuoteRepository
import com.example.stock.core.domain.hedge.repository.HedgeCashAccountConfigRepository
import com.example.stock.core.domain.hedge.repository.HedgeCashBalanceRepository
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.HedgeRatioPresetRepository
import com.example.stock.core.domain.hedge.repository.HedgeWithdrawPresetRepository
import com.example.stock.core.domain.hedge.repository.HedgeRulesRepository
import com.example.stock.core.domain.hedge.repository.HedgeSnapshotRepository
import com.example.stock.core.domain.hedge.repository.MarginRecordRepository
import com.example.stock.core.domain.hedge.repository.OptionIncomeTransferRepository
import com.example.stock.core.domain.hedge.repository.OptionReserveClearRepository
import com.example.stock.core.domain.hedge.repository.OptionRentConfigRepository
import com.example.stock.core.domain.hedge.repository.OptionSpreadRepository
import com.example.stock.core.domain.hedge.repository.RebalanceRecordRepository
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import com.example.stock.core.domain.hedge.repository.SpotQuoteRefresher
import com.example.stock.core.domain.hedge.repository.TaiexIndexRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

/**
 * 避險功能（只有 personal 有）：把 domain 的 Repository 介面綁到 data 層的實作。
 * 資料庫與 DAO 在 HedgeDatabaseModule。
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class HedgeRepositoryModule {

    @Binds
    abstract fun bindSpotHoldingsSource(impl: CoreSpotHoldingsSource): SpotHoldingsSource

    @Binds
    abstract fun bindFuturesContractSpecRepository(impl: FuturesContractSpecRepositoryImpl): FuturesContractSpecRepository

    @Binds
    abstract fun bindFuturesManualPriceRepository(impl: FuturesManualPriceRepositoryImpl): FuturesManualPriceRepository

    @Binds
    abstract fun bindFuturesPositionRepository(impl: FuturesPositionRepositoryImpl): FuturesPositionRepository

    @Binds
    abstract fun bindHedgeRulesRepository(impl: HedgeRulesRepositoryImpl): HedgeRulesRepository

    // 2026-12-17：空單比例預設組
    @Binds
    abstract fun bindHedgeRatioPresetRepository(impl: HedgeRatioPresetRepositoryImpl): HedgeRatioPresetRepository

    // 2026-12-18：出金門檻預設組
    @Binds
    abstract fun bindHedgeWithdrawPresetRepository(impl: HedgeWithdrawPresetRepositoryImpl): HedgeWithdrawPresetRepository

    @Binds
    abstract fun bindMarginRecordRepository(impl: MarginRecordRepositoryImpl): MarginRecordRepository

    @Binds
    abstract fun bindRebalanceRecordRepository(impl: RebalanceRecordRepositoryImpl): RebalanceRecordRepository

    @Binds
    abstract fun bindHedgeSnapshotRepository(impl: HedgeSnapshotRepositoryImpl): HedgeSnapshotRepository

    @Binds
    abstract fun bindHedgeClock(impl: SystemHedgeClock): HedgeClock

    @Binds
    abstract fun bindHedgeCashBalanceRepository(impl: HedgeCashBalanceRepositoryImpl): HedgeCashBalanceRepository

    @Binds
    abstract fun bindSpotQuoteRefresher(impl: CoreSpotQuoteRefresher): SpotQuoteRefresher

    @Binds
    abstract fun bindFuturesQuoteRepository(impl: FuturesQuoteRepositoryImpl): FuturesQuoteRepository

    @Binds
    abstract fun bindFuturesQuoteFetcher(impl: TaifexFuturesQuoteFetcher): FuturesQuoteFetcher

    @Binds
    abstract fun bindHedgeCashAccountConfigRepository(impl: HedgeCashAccountConfigRepositoryImpl): HedgeCashAccountConfigRepository

    @Binds
    abstract fun bindFuturesMarginFetcher(impl: TaifexFuturesMarginFetcher): FuturesMarginFetcher

    // 雜項 24 第二段：期交所 MIS 盤中／夜盤報價
    @Binds
    abstract fun bindFuturesMisFetcher(impl: TaifexFuturesMisFetcher): FuturesMisFetcher

    // 卡 56：期貨出入金紀錄與核心現金帳戶的成對寫入
    @Binds
    abstract fun bindFuturesCashTransferRepository(impl: FuturesCashTransferRepositoryImpl): FuturesCashTransferRepository

    @Binds
    abstract fun bindCoreCashTransferWriter(impl: CoreCashTransferWriterImpl): CoreCashTransferWriter

    // 卡 57：收租買回和核心現貨買進成對寫入
    @Binds
    abstract fun bindCoreSpotBuyWriter(impl: CoreSpotBuyWriterImpl): CoreSpotBuyWriter

    // 卡 57：選擇權收租
    @Binds
    abstract fun bindOptionSpreadRepository(impl: OptionSpreadRepositoryImpl): OptionSpreadRepository

    @Binds
    abstract fun bindOptionRentConfigRepository(impl: OptionRentConfigRepositoryImpl): OptionRentConfigRepository

    @Binds
    abstract fun bindOptionIncomeTransferRepository(impl: OptionIncomeTransferRepositoryImpl): OptionIncomeTransferRepository

    @Binds
    abstract fun bindOptionReserveClearRepository(impl: OptionReserveClearRepositoryImpl): OptionReserveClearRepository

    // 加進核心宣告的 Set<AccountDeletionHook>（見 src/main 的 AccountDeletionHookModule）
    @Binds
    @IntoSet
    abstract fun bindHedgeAccountDeletionHook(impl: HedgeAccountDeletionHook): AccountDeletionHook

    // 雜項 24：首頁「更新」時順便更新期貨價格與原始保證金
    @Binds
    @IntoSet
    abstract fun bindHedgeQuoteRefreshHook(impl: HedgeQuoteRefreshHook): QuoteRefreshHook

    @Binds
    abstract fun bindFuturesDisplayPreferences(impl: FuturesDisplayPreferencesImpl): FuturesDisplayPreferences

    @Binds
    abstract fun bindTaiexIndexRepository(impl: TaiexIndexRepositoryImpl): TaiexIndexRepository

    // 2026-12-18：整體資產（含避險）每日紀錄與帳戶選擇
    @Binds
    abstract fun bindTotalAssetRepository(impl: TotalAssetRepositoryImpl): TotalAssetRepository

    // 2026-12-24：自己新增的其他資產
    @Binds
    abstract fun bindOtherAssetRepository(impl: OtherAssetRepositoryImpl): OtherAssetRepository

    // 2026-12-18：質押和貸款
    @Binds
    abstract fun bindDebtRepository(impl: DebtRepositoryImpl): DebtRepository

    // 2026-12-23：質押公司
    @Binds
    abstract fun bindPledgeCompanyRepository(impl: PledgeCompanyRepositoryImpl): PledgeCompanyRepository

    @Binds
    abstract fun bindPledgeAlertPreferences(impl: PledgeAlertPreferencesImpl): PledgeAlertPreferences

    // 2026-12-18：整體資產「扣掉出入金」與資產頁顯示設定
    @Binds
    abstract fun bindTotalAssetFlowSource(impl: CoreTotalAssetFlowSource): TotalAssetFlowSource

    @Binds
    abstract fun bindTotalAssetDisplayPreferences(impl: TotalAssetDisplayPreferencesImpl): TotalAssetDisplayPreferences
}
