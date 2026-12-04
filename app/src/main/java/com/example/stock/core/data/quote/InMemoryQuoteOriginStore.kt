package com.example.stock.core.data.quote

import com.example.stock.core.domain.quote.QuoteOrigin
import com.example.stock.core.domain.quote.QuoteOriginStore
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@Singleton
class InMemoryQuoteOriginStore @Inject constructor() : QuoteOriginStore {
    private val _origins = MutableStateFlow<Map<String, QuoteOrigin>>(emptyMap())
    override val origins = _origins.asStateFlow()

    override fun put(origins: Map<String, QuoteOrigin>) = _origins.update { it + origins }
}
