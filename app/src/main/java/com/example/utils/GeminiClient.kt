package com.example.utils

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object GeminiClient {
    private const val TAG = "GeminiClient"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent"

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun solveAssignment(
        apiKeyOverride: String?,
        prompt: String,
        imageBytes: ByteArray? = null,
        imageMimeType: String? = null
    ): String = withContext(Dispatchers.IO) {
        val apiKey = if (!apiKeyOverride.isNullOrBlank()) apiKeyOverride else BuildConfig.GEMINI_API_KEY
        
        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
            Log.w(TAG, "Gemini API key is not configured or is the default placeholder.")
            return@withContext "API_KEY_MISSING"
        }

        val url = "$BASE_URL?key=$apiKey"

        val requestBodyJson = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", prompt)
                        })
                        if (imageBytes != null && imageMimeType != null) {
                            val base64Data = android.util.Base64.encodeToString(imageBytes, android.util.Base64.NO_WRAP)
                            put(JSONObject().apply {
                                put("inlineData", JSONObject().apply {
                                    put("mimeType", imageMimeType)
                                    put("data", base64Data)
                                })
                            })
                        }
                    })
                })
            })
        }

        val body = requestBodyJson.toString().toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url(url)
            .post(body)
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val bodyString = response.body?.string()
                if (!response.isSuccessful) {
                    Log.e(TAG, "Request failed with code ${response.code}: $bodyString")
                    return@withContext "API_ERROR: ${response.code}"
                }
                if (bodyString == null) {
                    return@withContext "API_ERROR: Empty response"
                }

                val jsonResponse = JSONObject(bodyString)
                val textResponse = jsonResponse
                    .getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")

                textResponse
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception during Gemini API call", e)
            "API_ERROR: ${e.message}"
        }
    }

    suspend fun scanDocumentToText(
        apiKeyOverride: String?,
        imageBytes: ByteArray,
        imageMimeType: String
    ): String = withContext(Dispatchers.IO) {
        val apiKey = if (!apiKeyOverride.isNullOrBlank()) apiKeyOverride else BuildConfig.GEMINI_API_KEY
        
        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
            Log.w(TAG, "Gemini API key is not configured or is the default placeholder.")
            return@withContext "API_KEY_MISSING"
        }

        val url = "$BASE_URL?key=$apiKey"
        val prompt = "You are a professional document scanner. Transcribe all readable text, math equations, handwriting, questions, or codes from this image verbatim. Do not add conversational intro or outro. Output only the clean extracted text."

        val requestBodyJson = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", prompt)
                        })
                        val base64Data = android.util.Base64.encodeToString(imageBytes, android.util.Base64.NO_WRAP)
                        put(JSONObject().apply {
                            put("inlineData", JSONObject().apply {
                                put("mimeType", imageMimeType)
                                put("data", base64Data)
                            })
                        })
                    })
                })
            })
        }

        val body = requestBodyJson.toString().toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url(url)
            .post(body)
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val bodyString = response.body?.string()
                if (!response.isSuccessful) {
                    Log.e(TAG, "Document scanning request failed with code ${response.code}: $bodyString")
                    return@withContext "API_ERROR: ${response.code}"
                }
                if (bodyString == null) {
                    return@withContext "API_ERROR: Empty response"
                }

                val jsonResponse = JSONObject(bodyString)
                val textResponse = jsonResponse
                    .getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")

                textResponse.trim()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception during document scanning API call", e)
            "API_ERROR: ${e.message}"
        }
    }

    suspend fun generateWeeklySummary(
        apiKeyOverride: String?,
        prompt: String
    ): String = withContext(Dispatchers.IO) {
        val apiKey = if (!apiKeyOverride.isNullOrBlank()) apiKeyOverride else BuildConfig.GEMINI_API_KEY
        
        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
            Log.w(TAG, "Gemini API key is not configured or is the default placeholder.")
            return@withContext "API_KEY_MISSING"
        }

        val url = "$BASE_URL?key=$apiKey"

        val requestBodyJson = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", prompt)
                        })
                    })
                })
            })
            // Request structured JSON response
            put("generationConfig", JSONObject().apply {
                put("responseMimeType", "application/json")
                put("responseSchema", JSONObject().apply {
                    put("type", "OBJECT")
                    put("properties", JSONObject().apply {
                        put("summary", JSONObject().apply {
                            put("type", "STRING")
                            put("description", "A highly detailed visual paragraph summarizing the user's weekly task execution trends, citing completed vs total counts and focus strengths or weaknesses.")
                        })
                        put("advice", JSONObject().apply {
                            put("type", "STRING")
                            put("description", "A list of 3 to 4 hyper-actionable, bullet-pointed, custom suggestions to maximize effectiveness next week.")
                        })
                    })
                    put("required", JSONArray().apply {
                        put("summary")
                        put("advice")
                    })
                })
            })
        }

        val body = requestBodyJson.toString().toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url(url)
            .post(body)
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val bodyString = response.body?.string()
                if (!response.isSuccessful) {
                    Log.e(TAG, "Request failed with code ${response.code}: $bodyString")
                    return@withContext "API_ERROR: ${response.code}"
                }
                if (bodyString == null) {
                    return@withContext "API_ERROR: Empty response"
                }

                val jsonResponse = JSONObject(bodyString)
                val textResponse = jsonResponse
                    .getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")

                textResponse
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception during Gemini API call", e)
            "API_ERROR: ${e.message}"
        }
    }
}
