package com.project.course.myfinance.currency

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class NbuExchangeDto(
    @SerializedName("r030") val r030: Int,
    @SerializedName("txt") val name: String,
    @SerializedName("rate") val rate: Double,
    @SerializedName("cc") val code: String,
    @SerializedName("exchangedate") val exchangeDate: String
)

data class PrivatBankRateDto(
    @SerializedName("ccy") val ccy: String,
    @SerializedName("base_ccy") val baseCcy: String,
    @SerializedName("buy") val buy: String,
    @SerializedName("sale") val sale: String
)

data class MonobankRateDto(
    @SerializedName("currencyCodeA") val currencyCodeA: Int,
    @SerializedName("currencyCodeB") val currencyCodeB: Int,
    @SerializedName("date") val date: Long,
    @SerializedName("rateBuy") val rateBuy: Double,
    @SerializedName("rateSell") val rateSell: Double
)

data class CurrencyRate(
    val code: String,
    val name: String,
    val rate: Double,
    val buyRate: Double = rate,
    val sellRate: Double = rate,
    val date: String,
    val source: String = "НБУ"
)

data class HistoricalRatePoint(
    val dateLabel: String,
    val fullDate: String,
    val rate: Double
)

object CurrencyRepository {
    private val gson = Gson()
    private val kyivTz = TimeZone.getTimeZone("Europe/Kyiv")
    private val supportedCodes = listOf("USD", "EUR", "PLN", "GBP", "CHF")

    private var cachedCommercialRates: Map<String, Triple<Double, Double, String>> = emptyMap()
    private var lastCommercialFetchTime: Long = 0L
    private const val CACHE_TTL_MS = 5 * 60 * 1000L

    suspend fun fetchCurrentRates(): List<CurrencyRate> = coroutineScope {
        val nbuDeferred = async(Dispatchers.IO) { fetchNbuRates() }
        val commercialDeferred = async(Dispatchers.IO) { fetchCommercialBuySellRates() }

        val nbuItems = nbuDeferred.await()
        val commercialMap = commercialDeferred.await()

        nbuItems.filter { it.code in supportedCodes }
            .sortedBy { supportedCodes.indexOf(it.code) }
            .map { nbu ->
                val commercial = commercialMap[nbu.code]
                CurrencyRate(
                    code = nbu.code,
                    name = nbu.name,
                    rate = nbu.rate,
                    buyRate = commercial?.first ?: nbu.rate,
                    sellRate = commercial?.second ?: nbu.rate,
                    date = nbu.exchangeDate,
                    source = commercial?.third ?: "НБУ"
                )
            }
    }

    private fun fetchNbuRates(): List<NbuExchangeDto> {
        return try {
            val json =
                getRequest("https://bank.gov.ua/NBUStatService/v1/statdirectory/exchange?json")
            val type = object : TypeToken<List<NbuExchangeDto>>() {}.type
            gson.fromJson(json, type) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun fetchCommercialBuySellRates(): Map<String, Triple<Double, Double, String>> {
        val now = System.currentTimeMillis()
        if (cachedCommercialRates.isNotEmpty() && (now - lastCommercialFetchTime) < CACHE_TTL_MS) {
            return cachedCommercialRates
        }

        val privatResult = fetchFromPrivatBank()
        if (privatResult.isNotEmpty()) {
            cachedCommercialRates = privatResult
            lastCommercialFetchTime = now
            return privatResult
        }

        val monoResult = fetchFromMonobank()
        if (monoResult.isNotEmpty()) {
            cachedCommercialRates = monoResult
            lastCommercialFetchTime = now
            return monoResult
        }

        return cachedCommercialRates
    }

    private fun fetchFromPrivatBank(): Map<String, Triple<Double, Double, String>> {
        return try {
            val json =
                getRequest("https://api.privatbank.ua/p24api/pubinfo?json&exchange&coursid=5")
            val type = object : TypeToken<List<PrivatBankRateDto>>() {}.type
            val items: List<PrivatBankRateDto> = gson.fromJson(json, type) ?: emptyList()

            val result = mutableMapOf<String, Triple<Double, Double, String>>()
            for (item in items) {
                if (item.baseCcy == "UAH" && (item.ccy == "USD" || item.ccy == "EUR")) {
                    val buy = item.buy.toDoubleOrNull()
                    val sale = item.sale.toDoubleOrNull()
                    if (buy != null && sale != null && buy > 0 && sale > 0) {
                        result[item.ccy] = Triple(buy, sale, "ПриватБанк")
                    }
                }
            }
            result
        } catch (e: Exception) {
            emptyMap()
        }
    }

    private fun fetchFromMonobank(): Map<String, Triple<Double, Double, String>> {
        return try {
            val json = getRequest("https://api.monobank.ua/bank/currency")
            val type = object : TypeToken<List<MonobankRateDto>>() {}.type
            val items: List<MonobankRateDto> = gson.fromJson(json, type) ?: emptyList()

            val result = mutableMapOf<String, Triple<Double, Double, String>>()
            for (item in items) {
                if (item.currencyCodeB == 980 && item.rateBuy > 0 && item.rateSell > 0) {
                    val code = when (item.currencyCodeA) {
                        840 -> "USD"
                        978 -> "EUR"
                        else -> null
                    }
                    if (code != null) {
                        result[code] = Triple(item.rateBuy, item.rateSell, "Monobank")
                    }
                }
            }
            result
        } catch (e: Exception) {
            emptyMap()
        }
    }

    suspend fun fetchLast7DaysHistory(currencyCode: String): List<HistoricalRatePoint> =
        coroutineScope {
            val apiDateFormat = SimpleDateFormat("yyyyMMdd", Locale.US).apply { timeZone = kyivTz }
            val shortLabelFormat = SimpleDateFormat("dd.MM", Locale.US).apply { timeZone = kyivTz }
            val fullDateFormat =
                SimpleDateFormat("dd.MM.yyyy", Locale.US).apply { timeZone = kyivTz }

            val deferredPoints = (6 downTo 0).map { daysAgo ->
                async(Dispatchers.IO) {
                    try {
                        val cal = Calendar.getInstance(kyivTz).apply {
                            add(Calendar.DAY_OF_YEAR, -daysAgo)
                        }
                        val queryDate = apiDateFormat.format(cal.time)
                        val url =
                            "https://bank.gov.ua/NBUStatService/v1/statdirectory/exchange?valcode=$currencyCode&date=$queryDate&json"
                        val json = getRequest(url)
                        val type = object : TypeToken<List<NbuExchangeDto>>() {}.type
                        val list: List<NbuExchangeDto> = gson.fromJson(json, type) ?: emptyList()

                        list.firstOrNull()?.let { dto ->
                            HistoricalRatePoint(
                                dateLabel = shortLabelFormat.format(cal.time),
                                fullDate = fullDateFormat.format(cal.time),
                                rate = dto.rate
                            )
                        }
                    } catch (e: Exception) {
                        null
                    }
                }
            }

            deferredPoints.awaitAll().filterNotNull()
        }

    private fun getRequest(urlString: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
        }
        return try {
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}