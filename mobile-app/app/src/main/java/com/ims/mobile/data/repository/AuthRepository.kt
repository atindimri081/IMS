package com.ims.mobile.data.repository

import com.ims.mobile.data.local.datastore.PreferencesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class AuthUser(
    val username: String,
    val name: String,
    val role: String,
    val token: String
)

sealed class AuthResult {
    data class Success(val user: AuthUser) : AuthResult()
    data class Error(val message: String) : AuthResult()
}

@Singleton
class AuthRepository @Inject constructor(
    private val preferencesManager: PreferencesManager
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    val currentUsername: Flow<String?> = preferencesManager.authUsername
    val currentUserName: Flow<String?> = preferencesManager.authUserName
    val currentUserRole: Flow<String?> = preferencesManager.authUserRole
    val isLoggedIn: Flow<Boolean> = preferencesManager.isLoggedIn

    suspend fun login(username: String, password: String): AuthResult = withContext(Dispatchers.IO) {
        val trimmedUser = username.trim().lowercase()
        val jsonPayload = JSONObject().apply {
            put("username", trimmedUser)
            put("password", password)
        }.toString()

        val requestBody = jsonPayload.toRequestBody("application/json".toMediaType())

        // Try primary local backend ports (emulator 10.0.2.2 or direct host 127.0.0.1)
        val candidateUrls = listOf(
            "http://10.0.2.2:5001/api/auth/login",
            "http://127.0.0.1:5001/api/auth/login"
        )

        for (url in candidateUrls) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .post(requestBody)
                    .build()

                val response = httpClient.newCall(request).execute()
                val responseBody = response.body?.string() ?: ""

                if (response.isSuccessful) {
                    val resJson = JSONObject(responseBody)
                    val token = resJson.optString("token", "dummy_token")
                    val userObj = resJson.getJSONObject("user")
                    val name = userObj.optString("name", username)
                    val role = userObj.optString("role", "USER")

                    preferencesManager.saveAuthSession(token, trimmedUser, name, role)
                    return@withContext AuthResult.Success(
                        AuthUser(username = trimmedUser, name = name, role = role, token = token)
                    )
                } else {
                    val errJson = try { JSONObject(responseBody) } catch (e: Exception) { null }
                    val errMsg = errJson?.optString("error") ?: "Authentication failed (HTTP ${response.code})"
                    // If server explicitly denied credentials, return Error immediately
                    if (response.code == 401 || response.code == 403) {
                        return@withContext AuthResult.Error(errMsg)
                    }
                }
            } catch (_: Exception) {
                // Continue to next candidate URL or fallback
            }
        }

        // Offline / Fallback Authentication for standalone device demo
        if (trimmedUser == "superadmin" && password == "SuperAdmin@2026") {
            preferencesManager.saveAuthSession("offline_token_superadmin", "superadmin", "System Superadmin", "SUPERADMIN")
            return@withContext AuthResult.Success(
                AuthUser("superadmin", "System Superadmin", "SUPERADMIN", "offline_token_superadmin")
            )
        } else if (trimmedUser == "operator" && password == "Operator@2026") {
            preferencesManager.saveAuthSession("offline_token_operator", "operator", "Sales & Store Operator", "USER")
            return@withContext AuthResult.Success(
                AuthUser("operator", "Sales & Store Operator", "USER", "offline_token_operator")
            )
        }

        AuthResult.Error("Unable to connect to IMS Server or invalid credentials.")
    }

    suspend fun logout() {
        preferencesManager.clearAuthSession()
    }
}
