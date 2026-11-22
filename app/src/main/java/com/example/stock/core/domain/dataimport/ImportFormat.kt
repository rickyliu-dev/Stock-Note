package com.example.stock.core.domain.dataimport

/**
 * 從其他記帳 App 轉入的 CSV 格式（卡 2a）。規格全文在 docs/資料匯入格式.md，兩邊要保持一致。
 *
 * [AI_PROMPT] 是設定頁「複製 AI 圖片轉 CSV 指令」複製的內容，也可以直接貼進 Gemini Gem 的指示。
 */
object ImportFormat {

    /** AI 格式的欄位順序（12 欄） */
    const val AI_HEADER = "type,symbol,name,price,shares,date,fee,tax,note,dividend,total,participatingShares"

    val AI_PROMPT: String = """
        請把附圖中的股票交易紀錄轉成 CSV。只輸出 CSV 內容，不要任何說明文字。

        【欄位】第一行固定是標題列，之後每筆交易一行，共 12 欄，順序如下：
        $AI_HEADER

        【共同規則】
        - 一次只處理一檔股票的全部交易；依日期由舊到新排列，同一天的交易保持截圖上的先後順序。
        - date：西元日期 yyyy-MM-dd（例如 2026-03-05）。
        - symbol：股票代號照原樣輸出，保留前導零與英文字母（例如 0050、00685L）。
        - 數字不要加千分位逗號、不要加貨幣符號。
        - name 或 note 裡有逗號時，整欄用雙引號包起來。
        - total：截圖上有實際收付金額就**一定要照填**，App 會用它反推手續費與稅。
        - fee（手續費）、tax（證交稅）：截圖上有就照填；**截圖上沒有就留空**，不要自己填 0、也不要自己算（有 total 時 App 從 total 反推，沒有 total 才依設定補算）。
        - 不確定的欄位留空，不要猜。

        【type 只能填下面這些值】（中文或英文都可以）
        - 買入 / BUY：填 price（成交價）、shares（股數）、total（實際付款金額）；截圖上有手續費才填 fee。
        - 賣出 / SELL：填 price、shares、total（實際入帳金額）；截圖上有手續費、證交稅才填 fee、tax。
        - 現金股息 / DIVIDEND：填 total（實際入帳金額）；有的話再填 price（每股配息）、shares（參與股數）、fee（匯費）。
        - 股票股利 / STOCK_DIVIDEND：填 shares（配到的股數）。
        - 股票分割 / SPLIT：填 shares（分割後增加的股數）。
        - 減資 / CAPITAL_REDUCTION：填 shares（減少的股數）、total（退還的現金）。
        - 入金 / DEPOSIT、出金 / WITHDRAW：填 total（金額，正數）；symbol 留空。
        - 調整 / ADJUSTMENT：填 total（把現金餘額直接設成這個數字）；symbol 留空。
        截圖上的交易不屬於以上任何一種時，type 照截圖原文填，App 會標成錯誤讓我處理。

        【範例】
        $AI_HEADER
        BUY,0050,元大台灣50,150.5,1000,2026-03-05,214,,,,,
        SELL,0050,元大台灣50,160,500,2026-06-10,114,80,,,,
        DIVIDEND,0050,元大台灣50,1.0,500,2026-07-18,10,,,,490,
        STOCK_DIVIDEND,2330,台積電,,20,2026-08-01,,,,,,
    """.trimIndent()
}
