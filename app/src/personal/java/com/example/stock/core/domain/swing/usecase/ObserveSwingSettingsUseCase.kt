package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.model.SwingSettingsData
import com.example.stock.core.domain.swing.repository.SwingAccountSource
import com.example.stock.core.domain.swing.repository.SwingRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** 季結算設定、目前的分配項目與核心的帳戶清單（卡 41） */
class ObserveSwingSettingsUseCase @Inject constructor(
    private val repository: SwingRepository,
    private val accountSource: SwingAccountSource
) {

    operator fun invoke(): Flow<SwingSettingsData> = combine(
        repository.observeSettings(),
        repository.observeBuckets(),
        accountSource.observeAccounts()
    ) { settings, buckets, accounts -> SwingSettingsData(settings, buckets, accounts) }
}
