package com.ims.mobile.data.ai

import com.ims.mobile.data.local.db.dao.AppSettingDao
import com.ims.mobile.data.local.db.entity.AppSettingEntity
import com.ims.mobile.util.CurrencyUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Health and connectivity status returned by the secure Firebase Gemini Cloud proxy.
 */
data class BackendHealthInfo(
    val status: String, // "connected", "offline", "unavailable"
    val model: String,
    val latencyMs: Long,
    val isSecretConfigured: Boolean,
    val serviceName: String,
    val endpointUrl: String,
    val errorMessage: String? = null
)

/**
 * Centralized Secure Gemini Client for IMS Mobile.
 * 
 * Invariants:
 * - Direct Gemini API keys are NEVER stored or transmitted by the Android client.
 * - All AI generative inferences are dispatched exclusively to the secure Firebase Cloud Functions (2nd Gen) proxy.
 * - Google Cloud Secret Manager manages the GEMINI_API_KEY server-side.
 * - Meaningful loading, success, failure, timeout and fallback states are provided.
 */
@Singleton
class SecureGeminiClient @Inject constructor(
    private val appSettingDao: AppSettingDao
) {
    companion object {
        const val KEY_BACKEND_URL = "ai_backend_url"
        const val DEFAULT_BACKEND_URL = "https://us-central1-ims-mobile-ai.cloudfunctions.net"
    }

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    /**
     * Resolves the active Firebase Functions backend URL from local configuration or defaults.
     */
    suspend fun getBackendBaseUrl(): String = withContext(Dispatchers.IO) {
        appSettingDao.get(KEY_BACKEND_URL)?.takeIf { it.isNotBlank() } ?: DEFAULT_BACKEND_URL
    }

    /**
     * Allows custom URL overrides (e.g. for regional deployments or local Firebase emulators).
     */
    suspend fun setBackendBaseUrl(url: String) = withContext(Dispatchers.IO) {
        appSettingDao.set(
            AppSettingEntity(
                key = KEY_BACKEND_URL,
                value = url.trim().removeSuffix("/"),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    /**
     * Pings the server-side healthCheck endpoint to test connectivity and model readiness.
     */
    suspend fun checkHealth(): BackendHealthInfo = withContext(Dispatchers.IO) {
        val baseUrl = getBackendBaseUrl()
        val healthUrl = "$baseUrl/healthCheck"
        val startTime = System.currentTimeMillis()

        try {
            val request = Request.Builder()
                .url(healthUrl)
                .get()
                .build()

            val response = okHttpClient.newCall(request).execute()
            val latency = System.currentTimeMillis() - startTime
            val responseBody = response.body?.string() ?: ""

            if (response.isSuccessful && responseBody.isNotBlank()) {
                val json = JSONObject(responseBody)
                val status = json.optString("status", "connected")
                val model = json.optString("model", "gemini-1.5-flash")
                val isConfigured = json.optBoolean("secretConfigured", true)
                val service = json.optString("service", "IMS Secure Gemini Proxy (2nd Gen)")

                BackendHealthInfo(
                    status = if (status == "connected" || status == "ok") "Connected" else status,
                    model = model,
                    latencyMs = latency,
                    isSecretConfigured = isConfigured,
                    serviceName = service,
                    endpointUrl = baseUrl
                )
            } else {
                val cleanMsg = when {
                    response.code == 404 -> "Proxy function pending deployment (HTTP 404)"
                    responseBody.contains("<html", ignoreCase = true) -> "Backend returned HTTP ${response.code}"
                    responseBody.isNotBlank() && responseBody.length < 120 -> "HTTP ${response.code}: $responseBody"
                    else -> "Backend returned HTTP ${response.code}"
                }
                BackendHealthInfo(
                    status = "Unavailable",
                    model = "gemini-1.5-flash",
                    latencyMs = latency,
                    isSecretConfigured = false,
                    serviceName = "Firebase 2nd Gen Proxy",
                    endpointUrl = baseUrl,
                    errorMessage = cleanMsg
                )
            }
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - startTime
            BackendHealthInfo(
                status = "Unavailable",
                model = "gemini-1.5-flash",
                latencyMs = latency,
                isSecretConfigured = false,
                serviceName = "Firebase 2nd Gen Proxy",
                endpointUrl = baseUrl,
                errorMessage = e.message ?: "Failed to connect to backend proxy"
            )
        }
    }

    /**
     * Sends extracted statement text to the secure server proxy for semantic transaction extraction.
     */
    suspend fun extractStatement(rawText: String): Result<ParsedStatementResult> = withContext(Dispatchers.IO) {
        val baseUrl = getBackendBaseUrl()
        val endpoint = "$baseUrl/extractStatement"

        try {
            val payload = JSONObject().apply {
                put("text", rawText)
            }

            val request = Request.Builder()
                .url(endpoint)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            val response = okHttpClient.newCall(request).execute()
            val responseBody = response.body?.string() ?: ""

            if (!response.isSuccessful) {
                return@withContext Result.failure(
                    Exception("Backend proxy error (HTTP ${response.code}): $responseBody")
                )
            }

            val rootJson = JSONObject(responseBody)
            if (!rootJson.optBoolean("success", false)) {
                val err = rootJson.optString("error", "Unknown backend error")
                return@withContext Result.failure(Exception(err))
            }

            val dataJson = rootJson.optJSONObject("data")
                ?: return@withContext Result.failure(Exception("Missing 'data' in backend response"))

            val customerName = dataJson.optString("customer_name").takeIf { it.isNotBlank() && it != "null" }
            val openingPaise = parsePaise(dataJson, "opening_balance")
            val closingPaise = parsePaise(dataJson, "closing_balance")

            val txArray = dataJson.optJSONArray("transactions") ?: JSONArray()
            val items = mutableListOf<ParsedStagedItem>()

            for (i in 0 until txArray.length()) {
                val tx = txArray.getJSONObject(i)
                val rawDate = tx.optString("date")
                val parsedDate = parseDateToEpoch(rawDate)
                val description = tx.optString("description", "Transaction $i")
                val type = if (tx.optString("type").equals("CREDIT", ignoreCase = true)) "CREDIT" else "DEBIT"
                val rawAmountStr = tx.optString("amount")
                val amountPaise = CurrencyUtils.parseRupeesToPaise(rawAmountStr)
                    ?: kotlin.math.round((tx.optDouble("amount", 0.0) * 100.0)).toLong().coerceAtLeast(0L)
                val confidence = tx.optDouble("confidence", 0.95).toFloat()

                if (amountPaise > 0L) {
                    items.add(
                        ParsedStagedItem(
                            rawDate = rawDate,
                            parsedDateEpochMs = parsedDate,
                            description = description,
                            type = type,
                            amountPaise = amountPaise,
                            confidence = confidence
                        )
                    )
                }
            }

            Result.success(
                ParsedStatementResult(
                    customerName = customerName,
                    openingBalancePaise = openingPaise,
                    closingBalancePaise = closingPaise,
                    transactions = items,
                    method = "GEMINI_SECURE_BACKEND"
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parsePaise(json: JSONObject, key: String): Long? {
        if (!json.has(key) || json.isNull(key)) return null
        val rawStr = json.optString(key)
        return CurrencyUtils.parseRupeesToPaise(rawStr)
            ?: try {
                val amount = json.getDouble(key)
                kotlin.math.round(amount * 100.0).toLong()
            } catch (_: Exception) {
                null
            }
    }

    private fun parseDateToEpoch(dateStr: String?): Long? {
        if (dateStr.isNullOrBlank()) return null
        val patterns = listOf(
            "dd/MM/yyyy", "dd-MM-yyyy", "yyyy-MM-dd",
            "dd MMM yyyy", "dd MMMM yyyy", "MM/dd/yyyy"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.ENGLISH).apply { isLenient = false }
                val parsed = sdf.parse(dateStr.trim())
                if (parsed != null) return parsed.time
            } catch (_: Exception) {}
        }
        return null
    }
}
