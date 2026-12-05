package com.example.travelroulette24.festive

import android.content.Context
import android.location.Geocoder
import android.os.Build
import androidx.core.content.edit
import com.example.travelroulette24.PreferenceHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.milliseconds

/**
 * Hybrid Country-Aware Holiday Calendar Engine:
 * 1. Detects device country & region from GPS/coordinates via [Geocoder] + BigDataCloud + [Locale] fallback.
 * 2. Detects country changes automatically and refreshes the local calendar.
 * 3. Fetches public holidays from Nager.Date (free, keyless, global ~115 countries) with OpenHolidaysAPI fallback,
 *    and caches per (countryCode, year) locally to protect battery & mobile data.
 */
object HolidayCalendarService {

    private const val CACHE_PREFS = "travel_roulette_holiday_cache"
    private const val CACHE_TTL_MS = 30L * 24L * 60L * 60L * 1000L

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    suspend fun resolveDeviceCountry(
        context: Context,
        latitude: Double,
        longitude: Double
    ): DeviceCountryInfo = withContext(Dispatchers.IO) {
        val geocoded = resolveViaAndroidGeocoder(context, latitude, longitude)
        if (geocoded != null && geocoded.countryCode.length == 2) {
            return@withContext geocoded
        }

        val bigData = resolveViaBigDataCloud(latitude, longitude)
        if (bigData != null && bigData.countryCode.length == 2) {
            return@withContext bigData
        }

        val savedCode = PreferenceHelper.getFestiveCountryCode()
        if (savedCode.length == 2) {
            return@withContext DeviceCountryInfo(
                countryCode = savedCode,
                countryName = PreferenceHelper.getFestiveCountryName().ifBlank { savedCode },
                adminArea = PreferenceHelper.getFestiveAdminArea().ifBlank { null }
            )
        }

        val locale = Locale.getDefault()
        val fallbackCode = locale.country.takeIf { it.length == 2 }?.uppercase(Locale.US) ?: "ES"
        val fallbackName = runCatching {
            Locale.Builder().setRegion(fallbackCode).build().getDisplayCountry(locale)
        }.getOrDefault(fallbackCode).ifBlank { fallbackCode }

        DeviceCountryInfo(
            countryCode = fallbackCode,
            countryName = fallbackName,
            adminArea = null
        )
    }

    suspend fun syncForCoordinates(
        context: Context,
        latitude: Double,
        longitude: Double,
        forceRefresh: Boolean = false
    ): FestiveCalendarSnapshot = withContext(Dispatchers.IO) {
        val countryInfo = resolveDeviceCountry(context, latitude, longitude)
        val previousCode = PreferenceHelper.getFestiveCountryCode()
        val countryChanged = previousCode.isNotBlank() &&
            !previousCode.equals(countryInfo.countryCode, ignoreCase = true)

        PreferenceHelper.setFestiveLocationInfo(
            countryCode = countryInfo.countryCode,
            countryName = countryInfo.countryName,
            adminArea = countryInfo.adminArea.orEmpty()
        )

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val yearsToFetch = if (today.monthValue >= 11) {
            listOf(today.year, today.year + 1)
        } else {
            listOf(today.year)
        }

        var loadedFromNetwork = false
        val allYearHolidays = mutableListOf<PublicHoliday>()
        for (year in yearsToFetch) {
            val (holidays, fetchedNet) = getOrFetchYearHolidays(
                context = context,
                countryCode = countryInfo.countryCode,
                year = year,
                forceRefresh = forceRefresh || countryChanged
            )
            if (fetchedNet) loadedFromNetwork = true
            allYearHolidays.addAll(holidays)
        }

        val regionalHolidays = FestiveBridgeDetector.filterHolidaysForRegion(
            holidays = allYearHolidays,
            adminArea = countryInfo.adminArea
        )
        val personalDays = PreferenceHelper.getPersonalDaysOffDates()
        val nextBridge = FestiveBridgeDetector.findNextQualifyingBridge(
            today = today,
            countryCode = countryInfo.countryCode,
            holidays = regionalHolidays,
            personalDaysOff = personalDays
        )
        val isolatedHint = FestiveBridgeDetector.findNextIsolatedHolidayHint(
            today = today,
            holidays = regionalHolidays,
            personalDaysOff = personalDays
        )

        PreferenceHelper.setCurrentFestiveWindow(nextBridge)
        PreferenceHelper.setFestiveIsolatedHint(isolatedHint)

        FestiveCalendarSnapshot(
            countryInfo = countryInfo,
            countryChanged = countryChanged,
            holidays = regionalHolidays,
            nextBridge = nextBridge,
            isolatedHint = isolatedHint,
            loadedFromNetwork = loadedFromNetwork
        )
    }

    /**
     * Re-evaluates bridges purely from local cached holidays + updated personal days off.
     */
    fun evaluateFromCache(context: Context): FestiveCalendarSnapshot? {
        val code = PreferenceHelper.getFestiveCountryCode().takeIf { it.length == 2 } ?: return null
        val name = PreferenceHelper.getFestiveCountryName().ifBlank { code }
        val adminArea = PreferenceHelper.getFestiveAdminArea().ifBlank { null }
        val today = LocalDate.now(ZoneId.systemDefault())
        val years = if (today.monthValue >= 11) listOf(today.year, today.year + 1) else listOf(today.year)

        val cached = years.flatMap { y -> loadCached(context, code, y)?.holidays.orEmpty() }
        val regionalHolidays = FestiveBridgeDetector.filterHolidaysForRegion(cached, adminArea)
        val personalDays = PreferenceHelper.getPersonalDaysOffDates()
        val nextBridge = FestiveBridgeDetector.findNextQualifyingBridge(
            today = today,
            countryCode = code,
            holidays = regionalHolidays,
            personalDaysOff = personalDays
        )
        val isolatedHint = FestiveBridgeDetector.findNextIsolatedHolidayHint(
            today = today,
            holidays = regionalHolidays,
            personalDaysOff = personalDays
        )
        PreferenceHelper.setCurrentFestiveWindow(nextBridge)
        PreferenceHelper.setFestiveIsolatedHint(isolatedHint)
        return FestiveCalendarSnapshot(
            countryInfo = DeviceCountryInfo(code, name, adminArea),
            countryChanged = false,
            holidays = regionalHolidays,
            nextBridge = nextBridge,
            isolatedHint = isolatedHint,
            loadedFromNetwork = false
        )
    }

    private fun getOrFetchYearHolidays(
        context: Context,
        countryCode: String,
        year: Int,
        forceRefresh: Boolean
    ): Pair<List<PublicHoliday>, Boolean> {
        val cached = loadCached(context, countryCode, year)
        val now = System.currentTimeMillis()
        if (!forceRefresh && cached != null && (now - cached.fetchedAtMs) < CACHE_TTL_MS) {
            return cached.holidays to false
        }

        val nagerList = fetchFromNagerDate(countryCode, year)
        if (!nagerList.isNullOrEmpty()) {
            saveCached(
                context,
                CachedCountryHolidays(countryCode, year, now, "Nager.Date", nagerList)
            )
            return nagerList to true
        }

        val openHolidaysList = fetchFromOpenHolidays(countryCode, year)
        if (!openHolidaysList.isNullOrEmpty()) {
            saveCached(
                context,
                CachedCountryHolidays(countryCode, year, now, "OpenHolidays", openHolidaysList)
            )
            return openHolidaysList to true
        }

        return (cached?.holidays ?: emptyList()) to false
    }

    internal fun parseNagerDateJson(rawJson: String): List<PublicHoliday> {
        val arr = runCatching { json.parseToJsonElement(rawJson).jsonArray }.getOrNull() ?: return emptyList()
        return arr.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val date = obj["date"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val localName = obj["localName"]?.jsonPrimitive?.content.orEmpty()
            val name = obj["name"]?.jsonPrimitive?.content.orEmpty().ifBlank { localName }
            val counties = (obj["counties"] as? JsonArray)
                ?.mapNotNull { runCatching { it.jsonPrimitive.content }.getOrNull() }
                .orEmpty()
            val types = (obj["types"] as? JsonArray)
                ?.mapNotNull { runCatching { it.jsonPrimitive.content }.getOrNull() }
                .orEmpty()
            PublicHoliday(
                dateIso = date,
                localName = localName.ifBlank { name },
                name = name,
                counties = counties,
                types = types
            )
        }
    }

    internal fun parseOpenHolidaysJson(rawJson: String): List<PublicHoliday> {
        val arr = runCatching { json.parseToJsonElement(rawJson).jsonArray }.getOrNull() ?: return emptyList()
        return arr.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val date = obj["startDate"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val namesArr = obj["name"] as? JsonArray
            val text = namesArr?.firstOrNull()?.let { n ->
                (n as? JsonObject)?.get("text")?.jsonPrimitive?.content
            }.orEmpty()
            if (text.isBlank()) return@mapNotNull null
            val subdivisions = (obj["subdivisions"] as? JsonArray)?.mapNotNull { sub ->
                (sub as? JsonObject)?.get("code")?.jsonPrimitive?.content
            }.orEmpty()
            PublicHoliday(
                dateIso = date,
                localName = text,
                name = text,
                counties = subdivisions,
                types = listOf("Public")
            )
        }
    }

    private fun fetchFromNagerDate(countryCode: String, year: Int): List<PublicHoliday>? {
        val url = "https://date.nager.at/api/v3/PublicHolidays/$year/${countryCode.uppercase(Locale.US)}"
        return try {
            val req = Request.Builder().url(url).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body.string()
                parseNagerDateJson(body).takeIf { it.isNotEmpty() }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchFromOpenHolidays(countryCode: String, year: Int): List<PublicHoliday>? {
        val lang = Locale.getDefault().language.ifBlank { "EN" }.uppercase(Locale.US)
        val url = "https://openholidaysapi.org/PublicHolidays?countryIsoCode=${countryCode.uppercase(Locale.US)}&validFrom=$year-01-01&validTo=$year-12-31&languageIsoCode=$lang"
        return try {
            val req = Request.Builder().url(url).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body.string()
                parseOpenHolidaysJson(body).takeIf { it.isNotEmpty() }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun cacheKey(countryCode: String, year: Int): String =
        "holidays_${countryCode.uppercase(Locale.US)}_$year"

    private fun loadCached(context: Context, countryCode: String, year: Int): CachedCountryHolidays? {
        val prefs = context.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(cacheKey(countryCode, year), null) ?: return null
        return runCatching { json.decodeFromString(CachedCountryHolidays.serializer(), raw) }.getOrNull()
    }

    private fun saveCached(context: Context, entry: CachedCountryHolidays) {
        val prefs = context.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
        prefs.edit {
            putString(cacheKey(entry.countryCode, entry.year), json.encodeToString(CachedCountryHolidays.serializer(), entry))
        }
    }

    private suspend fun resolveViaAndroidGeocoder(
        context: Context,
        latitude: Double,
        longitude: Double
    ): DeviceCountryInfo? {
        return try {
            if (!Geocoder.isPresent()) return null
            val geocoder = Geocoder(context, Locale.getDefault())
            val address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                withTimeoutOrNull(3000L.milliseconds) {
                    suspendCancellableCoroutine { cont ->
                        try {
                            geocoder.getFromLocation(latitude, longitude, 1) { addresses ->
                                if (cont.isActive) cont.resume(addresses.firstOrNull())
                            }
                        } catch (_: Exception) {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
            } ?: return null

            val code = address.countryCode?.trim()?.uppercase(Locale.US)?.takeIf { it.length == 2 }
                ?: return null
            val countryName = address.countryName?.trim().takeIf { !it.isNullOrBlank() } ?: code
            DeviceCountryInfo(
                countryCode = code,
                countryName = countryName,
                adminArea = address.adminArea?.trim()?.takeIf { it.isNotBlank() }
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveViaBigDataCloud(latitude: Double, longitude: Double): DeviceCountryInfo? {
        return try {
            val lang = Locale.getDefault().language.ifBlank { "en" }
            val url = URL(
                "https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=$latitude&longitude=$longitude&localityLanguage=$lang"
            )
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 2800
                readTimeout = 2800
                requestMethod = "GET"
            }
            conn.inputStream.bufferedReader().use { reader ->
                val obj = JSONObject(reader.readText())
                val code = obj.optString("countryCode").trim().uppercase(Locale.US)
                if (code.length != 2) return@use null
                val name = obj.optString("countryName").trim().ifBlank { code }
                val adminArea = obj.optString("principalSubdivision").trim().ifBlank { null }
                DeviceCountryInfo(
                    countryCode = code,
                    countryName = name,
                    adminArea = adminArea
                )
            }
        } catch (_: Exception) {
            null
        }
    }
}
