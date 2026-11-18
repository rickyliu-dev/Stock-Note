package com.example.stock.core.domain.hedge.model

/** 期貨帳戶維持率的狀態（避險功能架構 6.7） */
enum class MaintenanceStatus {
    /** 原始保證金合計 = 0：沒有部位 */
    NO_POSITION,

    /** 低於下限（預設 200%）：必補 */
    MUST_TOP_UP,

    /** 下限以上、低於基準（預設 300%）：低於基準 */
    BELOW_BASE,

    /** 維持率在基準以上 */
    OK
}
