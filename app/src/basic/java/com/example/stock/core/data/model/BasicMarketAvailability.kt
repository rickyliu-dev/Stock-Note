package com.example.stock.core.data.model

import javax.inject.Inject
import com.example.stock.core.domain.model.MarketAvailability
import com.example.stock.core.domain.model.SearchRegion

/** basic 只能搜尋、記錄台股。 */
class BasicMarketAvailability @Inject constructor() : MarketAvailability {
    override val searchRegions: Set<SearchRegion> = setOf(SearchRegion.TW)
}
