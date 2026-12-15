package com.example.stock.core.data.dividend

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.example.stock.core.domain.dividend.model.ExDividendEvent
import com.example.stock.core.domain.dividend.repository.ExDividendScheduleRepository
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 除息預告（配息提醒，2026-12-15）：證交所「除權除息預告表」公開資料，不需要登入或 key。資料來源：臺灣證券交易所。
 * 存在核心的 user_settings DataStore（JSON 字串），不動資料庫。Basic 和 Pro 共用（現貨配息提醒下放 Basic）。
 *
 * 預告表只列還沒除息的，所以每次抓到的會和存著的合併：同一檔同一個除息日用新的，
 * 除息日超過 [KEEP_DAYS] 天的丟掉。抓不到時回說明文字，存著的照用。
 */
@Singleton
class ExDividendScheduleRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val client: OkHttpClient,
    private val clock: Clock
) : ExDividendScheduleRepository {

    override val events: Flow<List<ExDividendEvent>> = dataStore.data.map { prefs -> decode(prefs[EVENTS]) }

    override val dismissed: Flow<Set<String>> = dataStore.data.map { prefs -> prefs[DISMISSED].orEmpty() }

    override suspend fun refresh(minAgeSeconds: Long): String? {
        if (minAgeSeconds > 0L) {
            val last = dataStore.data.first()[FETCHED_AT] ?: 0L
            if (clock.now().toEpochMilliseconds() - last < minAgeSeconds * 1_000L) return null
        }
        return try {
            val fresh = ExDividendScheduleParser.parse(get())
            val today = clock.todayIn(TimeZone.currentSystemDefault())
            dataStore.edit { prefs ->
                val merged = merge(decode(prefs[EVENTS]), fresh, today)
                prefs[EVENTS] = encode(merged)
                prefs[FETCHED_AT] = clock.now().toEpochMilliseconds()
                // 太舊的提醒 key 也一起清掉
                prefs[DISMISSED] = prefs[DISMISSED].orEmpty()
                    .filter { key -> key.substringAfterLast(':').let(::parseDate)?.let { it >= cutoff(today) } ?: false }
                    .toSet()
            }
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            "抓不到除息預告（${e.message}），配息提醒先用之前抓到的。"
        } catch (e: IllegalArgumentException) {
            "除息預告的資料格式不符（${e.message}），配息提醒先用之前抓到的。"
        }
    }

    override suspend fun dismiss(key: String) {
        dataStore.edit { it[DISMISSED] = it[DISMISSED].orEmpty() + key }
    }

    private suspend fun get(): String = withContext(Dispatchers.IO) {
        val url = URL.toHttpUrl().newBuilder()
            .addQueryParameter("response", "json")
            .addQueryParameter("_", clock.now().toEpochMilliseconds().toString())
            .build()
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            response.body?.string() ?: throw IOException("沒有回應內容")
        }
    }

    internal companion object {
        const val URL = "https://www.twse.com.tw/rwd/zh/exRight/TWT48U"
        const val KEEP_DAYS = 90
        val EVENTS = stringPreferencesKey("ex_dividend_events")
        val FETCHED_AT = longPreferencesKey("ex_dividend_fetched_at")
        val DISMISSED = stringSetPreferencesKey("dividend_reminder_dismissed")

        fun cutoff(today: LocalDate): LocalDate = today.minus(DatePeriod(days = KEEP_DAYS))

        /** 存著的和新抓的合併：同一檔同一天用新的，太舊的丟掉 */
        fun merge(stored: List<ExDividendEvent>, fresh: List<ExDividendEvent>, today: LocalDate): List<ExDividendEvent> {
            val freshKeys = fresh.map { it.code to it.exDate }.toSet()
            return (stored.filter { (it.code to it.exDate) !in freshKeys } + fresh)
                .filter { it.exDate >= cutoff(today) }
                .sortedWith(compareBy({ it.exDate }, { it.code }))
        }

        fun encode(events: List<ExDividendEvent>): String = buildJsonArray {
            events.forEach { event ->
                add(
                    buildJsonObject {
                        put("c", event.code)
                        put("n", event.name)
                        put("d", event.exDate.toString())
                        put("v", event.cashDividend.toPlainString())
                    }
                )
            }
        }.toString()

        /** 解不開的資料當作沒有，不要讓壞掉的快取擋住畫面 */
        fun decode(text: String?): List<ExDividendEvent> {
            if (text.isNullOrBlank()) return emptyList()
            val array = runCatching { Json.parseToJsonElement(text) as? JsonArray }.getOrNull() ?: return emptyList()
            return array.mapNotNull { element ->
                val obj = element as? JsonObject ?: return@mapNotNull null
                fun field(name: String) = (obj[name] as? JsonPrimitive)?.content
                ExDividendEvent(
                    code = field("c") ?: return@mapNotNull null,
                    name = field("n").orEmpty(),
                    exDate = field("d")?.let(::parseDate) ?: return@mapNotNull null,
                    cashDividend = field("v")?.toBigDecimalOrNull() ?: return@mapNotNull null
                )
            }
        }

        private fun parseDate(text: String): LocalDate? = runCatching { LocalDate.parse(text) }.getOrNull()
    }
}
