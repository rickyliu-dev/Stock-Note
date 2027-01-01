# 資料庫遷移規範

本 App 有三個 Room 資料庫，版本號各自獨立，schema 都匯出在 `app/schemas/` 並納入版控：

| 資料庫 | 手機上的檔名 | 存在於 | 目前版本 |
|---|---|---|---|
| `StockDatabase`（核心） | `stock_database` | basic、personal | 29 |
| `HedgeDatabase`（避險，`src/personal`） | `hedge_database` | 只有 personal | 43 |
| `MarketCacheDatabase`（市場資料快取） | `market_cache` | basic、personal | 2 |

下面的規範三個資料庫都適用。

## 為什麼要有這份規範
這個 App 記錄的是使用者的交易資料，升級時不能悄悄遺失。
因此 debug 與 release 版都不使用 `fallbackToDestructiveMigration()`：找不到遷移規則時，
寧可啟動失敗，也不清空資料。debug 版行為與 release 相同，遷移只需測一次；
開發中若資料庫壞掉，請手動清除 App 資料或重新安裝。

## 每次修改資料表時
1. 修改 Entity（新增、刪除欄位，或改型別）。
2. 把 `@Database(version = N)` 加 1。
3. 寫遷移：
    - 只是新增欄位、索引或資料表：用 `@AutoMigration(from = N, to = N + 1)`。
    - 刪除欄位、改名、改型別、拆表：手寫 `Migration(N, N + 1)`。
4. 編譯一次，讓 Room 產生新的 `N+1.json`，並納入版控。
5. 用上一版 release 的真實資料覆蓋安裝，確認資料還在、金額沒變。

## 不要做的事
- 不要修改已釋出版本的 schema JSON。
- 不要在版本號不變的情況下改 Entity，現有資料庫的結構指紋（identityHash）會對不上。
- 不要加回 `fallbackToDestructiveMigration()`（debug 版也不要）。

## 版本紀錄：StockDatabase
| DB 版本 | 說明 |
|---|---|
| 25 | 基準版本（更舊的版本沒有遷移路徑，不支援直接升級） |
| 26 | 質押和貸款（手寫 `HedgeMigration25To26`，2026-12-18）：新增 debt_record（id 自動產生、type PLEDGE／LOAN、name、principal、annualRateBp、startDate ISO、termMonths／monthlyPayment／pledgedSymbol／pledgedShares 可為 null、note）；total_asset_snapshot 加 debt（INTEGER，可為 null；舊的點是 null，畫面用負債紀錄推回那天）。不動舊資料。`26.json` 第一次編譯時產生，和 `23.json` ~ `25.json` 一起 commit |
| 26 | transactions 新增 (accountId, symbol, date) 索引（AutoMigration） |
| 27 | 新增 asset_snapshots 資產走勢表，主鍵 (accountId, date)，刪除帳戶時一併刪除（AutoMigration） |
| 28 | asset_snapshots 新增可為 null 的 investedCapital（投入本金＝總資產 − 累積損益；舊資料為 null）（AutoMigration，雜項 12） |
| 29 | 只改資料（手寫 `StockMigration28To29`，雜項 13）：transactions.symbol 的台股代號去掉 `.TW`／`.TWO`；stock_prices 兩種寫法都有時刪掉帶後綴的、其餘改名。schema 不變。雜項 19 修正：同一檔 `.TW` 與 `.TWO` 都有、沒有純代號時改用 `UPDATE OR IGNORE` 只留一筆、再刪掉剩下帶後綴的（原本撞主鍵當機，還原舊備份會遇到）|

## HedgeDatabase

- 程式碼：`app/src/personal/java/com/example/stock/core/data/hedge/HedgeDatabase.kt`，
  schema：`app/schemas/com.example.stock.core.data.hedge.HedgeDatabase/`。
- 從第一版就照本規範走：不使用 destructive migration、改 Entity 要升版並提供遷移。
- 與 `StockDatabase` 之間無法建外鍵：`accountId` 對應核心 `accounts.id`，資料庫不會自動清除。
  改由核心的 `DeleteAccountUseCase` 在帳戶刪除成功後呼叫 `AccountDeletionHook`，personal 的 `HedgeAccountDeletionHook` 刪掉該帳戶的 `hedge_symbol_config`（只加 DAO 方法，版本號不變），v7 起也刪 `hedge_cash_account_config`。
  hook 失敗只記 log、不擋核心刪除；留下的孤兒設定不會顯示也不會計入避險基礎。
- 雲端備份為 `hedge_ledger.personal.db`／`hedge_ledger.personal.debug.db`；還原時雲端缺少此檔不算失敗（舊備份沒有它）。

### 版本紀錄：HedgeDatabase
| DB 版本 | 說明 |
|---|---|
| 1 | 建立 hedge_symbol_config（避險標的設定），主鍵 (accountId, symbol)；includeInExposure 預設 false、weightTimes100 預設 100 |
| 2 | 新增三張表（AutoMigration）：futures_contract_spec（契約設定，主鍵 code）、futures_manual_price（手動現價，主鍵 (contractCode, contractMonth)）、futures_position（期貨部位，id 自動產生）。不建外鍵；日期存 ISO 字串、價格存 ×100 的整數 |
| 3 | 新增四張表（AutoMigration）：hedge_rules（規則參數，固定一列 id = 1，欄位都有預設值）、margin_record（維持率紀錄）、rebalance_record（再平衡紀錄，ratioBeforeBp 可為 null）、hedge_snapshot（週快照，主鍵 date，maintenancePct 可為 null） |
| 4 | 輔助 A（AutoMigration）：hedge_rules 加 reserveRatioBp（預設 1000）、sellCapBp（預設 2000）、sellSymbol（預設 '00685L'），既有那一列自動帶入預設值；新增 hedge_cash_balance（活存與空單取利未買餘額，固定一列 id = 1，只存最新值） |
| 5 | 輔助 B（AutoMigration）：hedge_rules 加 optionThreeMaxBp（選擇 3 開放門檻，預設 500）、defaultBuySymbol（選擇 2 預設買進標的，預設 '0050'），既有那一列自動帶入預設值 |
| 6 | 卡 3-6（AutoMigration ＋ `HedgeMigration5To6`）：futures_contract_spec 加 quoteCode（期交所契約代碼，可為 null）；新增 futures_quote（自動抓的期貨價格，主鍵 (contractCode, contractMonth)）。升級後 onPostMigrate 替 SRF、TMF、MTX、TX 補上 quoteCode = code；全新安裝由 `FuturesContractSpecDao.insertDefaultsIfEmpty` 用同一句 SQL 補 |
| 7 | 卡 29（AutoMigration）：hedge_rules 加 reserveMultipleTimes100（備用金池 T 倍數 ×100，預設 450），既有那一列自動帶入預設值；新增 hedge_cash_account_config（參與避險的現金帳戶，主鍵 accountId，includeInPool 預設 false）。`reserveRatioBp` 與 `hedge_cash_balance` 停用但保留（之後確定不需要再手寫遷移刪除） |
| 8 | 卡 30（AutoMigration）：futures_contract_spec 加 marginAutoUpdate（是否自動更新原始保證金，預設 1）、marginDate（期交所公告日期，ISO，可為 null＝手動） |
| 9 | 卡 31（AutoMigration）：futures_contract_spec 加 feePerLot（每口手續費，預設 0）、taxRatePpm（期交稅率，百萬分之幾，預設 20 = 十萬分之二）；既有契約自動帶入預設值 |
| 10 | 只改資料（手寫 `HedgeMigration9To10`，雜項 13）：hedge_symbol_config 台股代號去後綴（同帳戶兩種寫法都有時保留純代號那筆）；hedge_rules 的 sellSymbol、defaultBuySymbol 與 futures_contract_spec 的 proxySymbol 一併轉換。schema 不變。雜項 19 修正：① 子查詢外層欄位沒寫表名，原本會把「有任何純代號的帳戶」裡所有帶後綴設定刪掉，已改寫表名；② 同帳戶 `.TW` 與 `.TWO` 都有、沒有純代號時兩筆都不轉，由避險週檢視頁詢問保留哪一筆 |
| 11 | 卡 41（AutoMigration）：新增波段帳戶季結算的五張表（Entity 在 `core/data/swing`）：swing_config（設定，固定一列 id = 1，swingAccountId 可為 null，profitShareBp 預設 5000、cashCapBp 預設 8000）、swing_allocation_bucket（提領分配項目，id 自動產生）、swing_settlement（每季結算凍結值，主鍵 (year, quarter)，含當時的兩個比例；0050 價格 ×100 可為 null）、swing_settlement_allocation（每季分配明細，主鍵 (year, quarter, sortOrder)）、swing_withdrawal_mark（核心出金標記成分紅提領，主鍵 transactionId，索引 (year, quarter)）。不建外鍵 |
| 12 | 卡 53（AutoMigration）：hedge_rules 加資金規則 v1.0 的四個參數，既有那一列自動帶入預設值：reserveTargetBp（備用金池 T = 避險基礎 × 比例，預設 3333）、withdrawTriggerPct（出金門檻，預設 400，卡 54 用）、resetSellBelowTargetBp（上漲重置未達 T 的賣出比例，預設 5000，卡 55 用）、resetSellAtTargetBp（上漲重置已達 T 的賣出比例，預設 3333，卡 55 用）。`reserveMultipleTimes100` 停用但保留 |
| 13 | 卡 55（AutoMigration）：rebalance_record 加 actualMarketValue（實際市值，可為 null）、shortPriceTimes100（參考契約當下的現價 ×100，可為 null），舊紀錄都是 null |
| 14 | 卡 56（AutoMigration）：新增 futures_cash_transfer（期貨出入金紀錄：id 自動產生、date ISO 字串、direction WITHDRAW／DEPOSIT、amount、cashAccountId、coreTransactionId 可為 null、note），不建外鍵；刪除核心帳戶時不刪 |
| 15 | 雜項 28（AutoMigration）：新增 swing_debt_repayment（季結算以外償還前季欠帳：id 自動產生、date ISO 字串、amount、transactionId 對應核心出金可為 null、createdCoreWithdrawal、note），不建外鍵。金額從日期所在那一季結算的 E 扣掉，對應的核心出金不算進那一季的 C |
| 16 | 說明書 v0.11 空單取利獎勵（AutoMigration）：hedge_rules 加 shortProfitRewardPct（X%，預設 10，0–100）；futures_cash_transfer 加 rewardAmount（預設 0，空單取利出金轉進獎勵帳戶的金額，核心那筆金額 = amount − rewardAmount；全部進獎勵時 coreTransactionId 為 null） |
| 17 | 卡 57 選擇權收租（AutoMigration）：新增三張表，不建外鍵。option_spread（收租價差：id 自動產生、openDate ISO、type CALL／PUT、sellStrike、buyStrike、sets、premiumTimes100、closeDate 可為 null、realizedPnl 可為 null、takeProfitDate 可為 null、takeProfitAmount 可為 null、note）、option_rent_config（固定一列 id = 1：pointValue、strikeDistanceBp、lossShareBp、takeProfitMultipleTimes100、takeProfitSpendBp、rentKeepBp、rentBuyBackBp、donationYearlyTarget；沒有資料列時用預設 50／100／3333／200／5000／3333／3333／3600）、option_income_transfer（收租可用資金的去處：id、date ISO、kind SPEND（可花）／BUY_BACK（買回現貨）／DONATE（捐款）、amount、note；只記錄，不寫核心帳戶）。`17.json` 第一次編譯時產生，要一起 commit |
| 18 | 卡 57 收租買回連動現貨（手寫 `HedgeMigration17To18`，因為 v17 已裝到手機測試、`17.json` 還沒 commit）：option_income_transfer 加 coreTransactionId（INTEGER，可為 null）。買回現貨改成和核心帳戶的現貨買進成對寫入、成對刪除；可花、捐款和舊的買回紀錄是 null。`17.json`、`18.json` 要一起 commit；`17.json` 在上次編譯 v17 的電腦上，AutoMigration 16→17 需要它 |
| 19 | 避險頁改版（手寫 `HedgeMigration18To19`，因為 `17.json`、`18.json` 還沒 commit）：option_spread 加 expiryDate（TEXT ISO 日期，可為 null）。新增價差時預設下一個週三，自己確認或修改；舊的價差是 null，到修改對話框補。futures_position 加 dividendAdjustment（INTEGER NOT NULL DEFAULT 0，除息調整，元；舊部位是 0）。`19.json` 第一次編譯時產生，和 `17.json`、`18.json` 一起 commit |
| 24 | 空單比例預設組（手寫 `HedgeMigration23To24`，2026-12-17）：新增 hedge_ratio_preset（id 自動產生、name、lowerBandBp、targetBp、upperBandBp，三個比例一組）；hedge_rules 加 selectedRatioPresetId（INTEGER，可為 null，不建外鍵；選的那組被刪掉時讀成沒有選）。升級時沒有 hedge_rules 那一列就先補一列預設值，再把現在的三個比例存成第一組「平常」並選中它，計算不變。`23.json`、`24.json` 第一次編譯時產生，要一起 commit |
| 25 | 整體資產含避險（手寫 `HedgeMigration24To25`，2026-12-18）：新增 total_asset_snapshot（date ISO 主鍵、futuresEquity、cash、stockValue、hasFuturesEquity，每天一筆、同一天覆蓋；期貨權益不回補，升級後是空表）與 total_asset_config（固定一列 id = 1：selectedAccountIds 逗號分隔，null = 還沒選過、預設全部新台幣帳戶）。不動舊資料。`25.json` 第一次編譯時產生，和 `23.json`、`24.json` 一起 commit |
| 27 | 出金門檻預設組（手寫 `HedgeMigration26To27`，2026-12-18）：新增 hedge_withdraw_preset（id 自動產生、name、maintenanceFloorPct、maintenanceBasePct、withdrawTriggerPct），hedge_rules 加 selectedWithdrawPresetId（可為 null，不建外鍵）。升級時先補 hedge_rules 那一列（沒有的話），把現在的維持率下限、基準、出金門檻存成第一組「平常」並選中，計算不變 |
| 28 | 估算維持率不重複算收租（手寫 `HedgeMigration27To28`，2026-12-18）：margin_record 加 openSpreadIdsAtRecord（TEXT，可為 null）：輸入維持率時還開著的收租價差 id，逗號分隔，沒有就是空字串。舊紀錄是 null，估算改用日期推斷。不動舊資料。`27.json`、`28.json` 第一次編譯時產生，要一起 commit |
| 29 | 貸款利率調整（手寫 `HedgeMigration28To29`，2026-12-20）：新增 loan_rate_change（id 自動產生、debtId 對應 debt_record.id 不建外鍵、effectiveDate ISO 字串、annualRateBp、monthlyPayment 可為 null）。刪貸款時 DebtDao 一起刪。舊貸款沒有調整紀錄，debt_record 的年利率當撥款時的利率，計算不變。`29.json` 第一次編譯時產生，要一起 commit |
| 30 | 避險決策紀錄（手寫 `HedgeMigration29To30`，2026-12-19）：新增 hedge_decision_log（id 自動產生、date ISO、createdAtEpochMs、kind RATIO／WITHDRAW、fromPresetId／fromName 可為 null、fromSummary、toPresetId、toName、toSummary、reason、maintenancePctTimes100／hedgeRatioBp 可為 null）。切換空單比例或出金門檻預設組時寫一筆，預設組的名稱和數字抄一份存，不建外鍵。不動舊資料。`30.json` 第一次編譯時產生，和 `23.json` ~ `29.json` 一起 commit |
| 31 | 手動補整體資產紀錄（手寫 `HedgeMigration30To31`，2026-12-22）：新增 total_asset_manual（主鍵 date ISO、total、debt，都不可為 null）。和 total_asset_snapshot 分開放，App 每天自動存不會蓋掉；同一天兩邊都有時整體資產圖用手動那筆。不動舊資料。`31.json` 第一次編譯時產生，和 `23.json` ~ `30.json` 一起 commit |
| 32 | 負債年利率可以填到三位小數（手寫 `HedgeMigration31To32`，2026-12-22）：debt_record、loan_rate_change 的 annualRateBp（bp）改成 annualRatePpm（ppm = 舊值 × 100）。舊版 SQLite 不能改欄位名，兩張表重建後搬資料，id 不變。`32.json` 第一次編譯時產生，要一起 commit |
| 33 | 貸款剩餘本金校正（手寫 `HedgeMigration32To33`，2026-12-22）：新增 loan_balance_correction（id 自動產生、debtId 對應 debt_record.id 不建外鍵、date ISO 字串、balance 銀行顯示的剩餘本金）。刪貸款時 DebtDao 一起刪。舊貸款沒有校正，計算不變。`33.json` 第一次編譯時產生，要一起 commit |
| 34 | 貸款利息算法（手寫 `HedgeMigration33To34`，2026-12-22）：debt_record 加 interestMethod（TEXT NOT NULL，MONTHLY 每月固定／ACTUAL_DAYS 實際天數）。為了不用欄位預設值，整張表重建，舊資料都是 MONTHLY，id 不變。`34.json` 第一次編譯時產生，要一起 commit |
| 35 | 質押公司（手寫 `HedgeMigration34To35`，2026-12-23）：新增 pledge_company（id 自動產生、name、ratioMode COMBINED 整合／SEPARATE 單筆、defaultRatePpm 預設年利率可為 null）；debt_record 加 pledgeCompanyId（INTEGER，可為 null，對應 pledge_company.id 不建外鍵，貸款是 null）。舊質押照名稱建公司：去掉空白（含全形）、不分英文大小寫一樣的算同一家，名稱用最早借的那筆；那家年利率都一樣而且大於 0 才帶成預設，否則留空。負債原本的欄位和 id 都不動。v34 時存在 DataStore 的「單筆」（`pledge_ratio_separate_companies`）由 `PledgeCompanyRepositoryImpl` 第一次讀公司前搬進來，搬完刪掉。還有質押的公司不能刪。`35.json` 第一次編譯時產生，要一起 commit |
| 36 | 改比例不溯及既往（手寫 `HedgeMigration35To36`，2026-12-23）：欄位都是 INTEGER、可為 null。option_spread 加 takeProfitSpendBp（記錄取利當時的可花比例）、rentKeepBp、rentBuyBackBp、reserveSpendBp（記錄平倉當時的租金留存、租金買回、退回的預留金可花比例）。舊資料：已取利的補 5000，已平倉的補 3333／3333，**不看 option_rent_config 現在的值**（可能已經改過）；reserveSpendBp 一律留 null，代表舊規則（退回的預留金和租金一起分三份）。futures_cash_transfer 加 rewardPct（空單取利當時的 X，0–100），舊的從 獎勵 ÷ 出金 四捨五入推回來，一般出入金是 null。還原舊備份時走同一個遷移。原本的欄位都不動。`36.json` 第一次編譯時產生，要一起 commit |
| 37 | 維持率直接算進出入金（手寫 `HedgeMigration36To37`，2026-12-23）：margin_record 加 transferIdsAtRecord（TEXT，可為 null）：輸入維持率時已經記在 App 裡的期貨出入金 id，逗號分隔，沒有就是空字串。舊紀錄是 null，改用 netTransfersAtRecord 相減。原本的欄位都不動。`37.json` 第一次編譯時產生，要一起 commit |
| 38 | 自己新增其他資產（手寫 `HedgeMigration37To38`，2026-12-24）：新增 other_asset（id 自動產生、name、createdOn ISO、endDate ISO 可為 null，刪除時只填 endDate）與 other_asset_value（主鍵 assetId＋date ISO、amount 元；從 date 起一直用到下一筆，最早那筆就是「從哪天開始算」），不建外鍵，升級後是空表。total_asset_snapshot 不動，其他資產在讀的時候才加到自動紀錄上。total_asset_manual 重建一次，debt 改成可為 null（null = 沒填，用負債紀錄推回那天），舊資料照抄，0 還是 0。`38.json` 第一次編譯時產生，要一起 commit |
| 39 | 其他資產「這是現金」（手寫 `HedgeMigration38To39`，2026-12-24）：other_asset 加 isCash（INTEGER 0／1，預設 0）。已經有的項目都是沒勾，其他欄位和金額不動。`39.json` 第一次編譯時產生，要一起 commit |
| 40 | 虧損準備歸零（手寫 `HedgeMigration39To40`，2026-12-24）：新增 option_reserve_clear（id 自動產生、date ISO、amount 元，歸零當時的餘額）。升級後是空表，不會自己歸零；其他表不動。`40.json` 第一次編譯時產生，要一起 commit |
| 41 | 質押每日計息（手寫 `HedgeMigration40To41`，2026-12-24）：新增 pledge_principal_change（id 自動產生、debtId、date ISO、before 元＝這天之前的借款金額），還款或再借時才會多一筆。升級後是空表。loan_rate_change、loan_balance_correction 的欄位不變，質押也開始使用（balance 是未付利息）；其他表不動。`41.json` 第一次編譯時產生，要一起 commit |
| 42 | 波段季結算每個帳戶各自一條（手寫 `HedgeMigration41To42`，2026-12-30）：swing_settlement 主鍵改成 (accountId, year, quarter)、swing_settlement_allocation 主鍵改成 (accountId, year, quarter, sortOrder)，兩張表重建一次、其他欄位照抄；swing_withdrawal_mark、swing_debt_repayment 加 accountId（預設 0）。遷移時不猜帳戶，舊紀錄一律是 0（還沒確認）；打開 App 後由 `AssignLegacySwingRecordsUseCase` 歸戶：當時記的分紅提領／償還出金在哪個帳戶，或季末現金和庫存跟哪個帳戶的快照完全一樣，剛好對到一個才自動歸，否則在波段頁請使用者選（-1 = 原本的帳戶已經刪掉）。確認前不能結算。還原 v41 以前的備份也走這條。`42.json` 第一次編譯時產生，要一起 commit |
| 43 | 股票換帳戶（手寫 `HedgeMigration42To43`，2026-12-30）：新增 stock_move（id 自動產生、date ISO＝移動那天、symbol、name、sourceAccountId、targetAccountId、valueOut／valueIn 元＝當時市值、transactionIds＝移動的交易、cashEntryIds＝為了讓兩邊現金不變而補的入金／出金，後兩個都是逗號分隔的核心 transactions.id，沒有就是空字串）。升級後是空表，以前移過的不補；其他表不動。`43.json` 第一次編譯時產生，要一起 commit |
| 44 | 收租最大獲利扣手續費和稅（手寫 `HedgeMigration43To44`，2026-12-30）：option_rent_config 加 feeWednesday（預設 18）、feeFriday（預設 12）、feeMonthly（預設 12），元；option_spread 加 sellPremiumTimes100、buyPremiumTimes100（點 ×100）、expiryKind（WEDNESDAY／FRIDAY／MONTHLY）、feePerLot（元），都可為 null。舊紀錄推不回兩腳點數，四欄留 null，最大獲利照舊不扣，可以自己補填；其他欄位和表都不動。`44.json` 第一次編譯時產生，要一起 commit |

- 表與表之間不建外鍵（用代碼對應）：刪除契約設定前由 `DeleteFuturesContractSpecUseCase` 檢查有沒有部位在用。
- `futures_contract_spec` 的四筆預設契約不是在遷移時寫入，而是 `FuturesContractSpecRepositoryImpl` 開始觀察前「表是空的才寫入」，
  所以從 v1 升級與全新安裝走同一條路。
- `hedge_rules` 沒有資料列時 Repository 回傳 `HedgeRules` 的預設值，第一次修改才寫入；「恢復預設」是刪掉那一列。
- `swing_config` 同上：沒有資料列時用預設值。`swing_allocation_bucket` 的五個預設項目由 `SwingAllocationBucketDao.insertDefaultsIfEmpty` 在表是空的時候寫入（同 `futures_contract_spec`）。
- `stock_move` 給波段季結算和整體資產用：補的入金／出金記在原本的交易日，不是真的有錢進出，算出入金時跳過 cashEntryIds，改成移動那天照市值算移出、移入（波段季結算的部分從 2027-01-01 起先扣預估賣出手續費與證交稅，表裡存的仍是市值）。核心的交易被刪掉時找不到就忽略。
- `swing_config.swingAccountId`、四張 swing_* 表的 `accountId`（v42）、`swing_withdrawal_mark.transactionId` 對應核心的帳戶與交易，無法建外鍵：刪除波段帳戶時由 `SwingAccountDeletionHook` 把 swingAccountId 設回 null（結算紀錄保留）；核心的出金被刪除時標記不會自動刪，查詢時忽略。

## MarketCacheDatabase（市場資料快取）
- 程式碼：`app/src/main/java/com/example/stock/core/data/market/MarketCacheDatabase.kt`，
  schema：`app/schemas/com.example.stock.core.data.market.MarketCacheDatabase/`。
- 內容可以從後端（`docs/市場資料後端規格.md`）重建，所以和 `StockDatabase` 分開、不提供 `BackupTarget`（不進雲端備份與本地備份），也在 `backup_rules.xml`、`data_extraction_rules.xml` 排除 Android 系統備份。
- 雖然可以重建，仍照本規範走：不使用 destructive migration、改 Entity 要升版並提供遷移。

### 版本紀錄：MarketCacheDatabase
| DB 版本 | 說明 |
|---|---|
| 1 | 卡 A2：建立 daily_close（每日收盤），主鍵 (date, symbol)；日期存 ISO 字串、價格存 ×100 的整數；closeTimes100 為 null 代表這天查過但沒有收盤 |
| 2 | 卡 A4（AutoMigration）：新增 last_trades（每個代號最後一次的成交價），主鍵 symbol；source 存 LastTradeSource 的名稱。這張表不能從後端重建，但遺失只會退回快取或昨收 |
