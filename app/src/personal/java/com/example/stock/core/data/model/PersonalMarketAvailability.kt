package com.example.stock.core.data.model

import javax.inject.Inject
import com.example.stock.core.domain.model.MarketAvailability
import com.example.stock.core.domain.model.SearchRegion

/** personal 可搜尋台股、美股與混合搜尋。 */
class PersonalMarketAvailability @Inject constructor() : MarketAvailability {
    override val searchRegions: Set<SearchRegion> =
        setOf(SearchRegion.TW, SearchRegion.US, SearchRegion.ALL)
}
