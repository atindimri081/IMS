package com.ims.mobile.data.ai

import com.ims.mobile.util.CurrencyUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.regex.Pattern
import javax.inject.Inject
import javax.inject.Singleton

data class ParsedStagedItem(
    val rawDate: String?,
    val parsedDateEpochMs: Long?,
    val description: String,
    val type: String, // "DEBIT" or "CREDIT"
    val amountPaise: Long,
    val confidence: Float = 0.9f
)

data class ParsedStatementResult(
    val customerName: String?,
    val openingBalancePaise: Long?,
    val closingBalancePaise: Long?,
    val transactions: List<ParsedStagedItem>,
    val method: String // "GEMINI_SECURE_BACKEND" or "REGEX_HEURISTIC"
)

@Singleton
class GeminiStatementExtractor @Inject constructor(
    private val secureGeminiClient: SecureGeminiClient
) {
    suspend fun checkBackendHealth(): BackendHealthInfo {
        return secureGeminiClient.checkHealth()
    }

    suspend fun interpretStatement(
        rawText: String,
        apiKeyOverride: String? = null // Retained for backwards compatibility, ignored
    ): Result<ParsedStatementResult> = withContext(Dispatchers.IO) {
        // Step 1: Attempt semantic parsing via secure server-side Firebase Gemini proxy
        val backendResult = secureGeminiClient.extractStatement(rawText)
        if (backendResult.isSuccess) {
            return@withContext backendResult
        }

        // Step 2: If backend is unreachable or offline, fall back safely to on-device heuristics
        val heuristicResult = parseWithHeuristics(rawText)
        Result.success(heuristicResult)
    }

    private fun cleanJsonText(raw: String): String {
        var clean = raw.trim()
        if (clean.startsWith("```json")) {
            clean = clean.removePrefix("```json")
        }
        if (clean.startsWith("```")) {
            clean = clean.removePrefix("```")
        }
        if (clean.endsWith("```")) {
            clean = clean.removeSuffix("```")
        }
        return clean.trim()
    }

    private fun parsePaiseFromJson(obj: JSONObject, key: String): Long? {
        if (!obj.has(key) || obj.isNull(key)) return null
        return try {
            val amount = obj.getDouble(key)
            (amount * 100.0).toLong()
        } catch (_: Exception) {
            null
        }
    }

    fun parseWithHeuristics(rawText: String): ParsedStatementResult {
        val lines = rawText.lines()
        val items = mutableListOf<ParsedStagedItem>()
        var openingPaise: Long? = null
        var closingPaise: Long? = null
        var inferredCustomer: String? = null

        val dateRegex = Pattern.compile("(\\b\\d{1,2}[-/.]\\d{1,2}[-/.]\\d{2,4}\\b)")
        val amountRegex = Pattern.compile("([₹Rs.]?\\s?\\d{1,3}(?:,\\d{3})*(?:\\.\\d{1,2})|\\b\\d+(?:\\.\\d{1,2})\\b)")

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isBlank()) continue

            // Detect Customer Name header
            if (inferredCustomer == null && (trimmed.contains("Account:", ignoreCase = true) ||
                        trimmed.contains("Customer:", ignoreCase = true) ||
                        trimmed.contains("M/s", ignoreCase = true) ||
                        trimmed.contains("Name:", ignoreCase = true))) {
                inferredCustomer = trimmed.substringAfter(":").trim().removePrefix("M/s").trim()
            }

            // Detect Opening Balance
            if (trimmed.contains("Opening Balance", ignoreCase = true) || trimmed.contains("Op Bal", ignoreCase = true)) {
                val matcher = amountRegex.matcher(trimmed)
                if (matcher.find()) {
                    openingPaise = CurrencyUtils.parseRupeesToPaise(matcher.group())
                }
                continue
            }

            // Detect Closing Balance
            if (trimmed.contains("Closing Balance", ignoreCase = true) || trimmed.contains("Cl Bal", ignoreCase = true)) {
                val matcher = amountRegex.matcher(trimmed)
                if (matcher.find()) {
                    closingPaise = CurrencyUtils.parseRupeesToPaise(matcher.group())
                }
                continue
            }

            // Transaction row detection: must contain a date and a monetary amount
            val dateMatcher = dateRegex.matcher(trimmed)
            if (dateMatcher.find()) {
                val dateStr = dateMatcher.group()
                val parsedDate = parseDateToEpoch(dateStr)

                val amountMatcher = amountRegex.matcher(trimmed)
                var lastAmountPaise: Long? = null
                while (amountMatcher.find()) {
                    val parsed = CurrencyUtils.parseRupeesToPaise(amountMatcher.group())
                    if (parsed != null && parsed > 0L) {
                        lastAmountPaise = parsed
                    }
                }

                if (lastAmountPaise != null && lastAmountPaise > 0L) {
                    val isCredit = trimmed.contains("Cr", ignoreCase = true) ||
                            trimmed.contains("Credit", ignoreCase = true) ||
                            trimmed.contains("Payment", ignoreCase = true) ||
                            trimmed.contains("Received", ignoreCase = true) ||
                            trimmed.contains("UPI", ignoreCase = true)

                    val type = if (isCredit) "CREDIT" else "DEBIT"
                    val desc = trimmed.replace(dateStr, "")
                        .replace(amountRegex.pattern().toRegex(), "")
                        .replace("(?i)(Cr|Dr|Credit|Debit)".toRegex(), "")
                        .trim()

                    items.add(
                        ParsedStagedItem(
                            rawDate = dateStr,
                            parsedDateEpochMs = parsedDate,
                            description = desc.ifBlank { "Statement Entry" },
                            type = type,
                            amountPaise = lastAmountPaise,
                            confidence = 0.75f
                        )
                    )
                }
            }
        }

        return ParsedStatementResult(
            customerName = inferredCustomer,
            openingBalancePaise = openingPaise,
            closingBalancePaise = closingPaise,
            transactions = items,
            method = "REGEX_HEURISTIC"
        )
    }

    private fun parseDateToEpoch(dateStr: String?): Long? {
        if (dateStr.isNullOrBlank()) return null
        val patterns = listOf(
            "dd/MM/yyyy", "dd-MM-yyyy", "yyyy-MM-dd",
            "dd.MM.yyyy", "dd MMM yyyy", "dd/MM/yy", "dd-MM-yy"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.getDefault())
                sdf.isLenient = false
                val date: Date? = sdf.parse(dateStr.trim())
                if (date != null) return date.time
            } catch (_: Exception) {}
        }
        return null
    }
}
