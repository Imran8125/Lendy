package com.example.nlu

import android.content.Context
import android.util.Base64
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
import java.io.IOException
import java.util.concurrent.TimeUnit

class RateLimitException(message: String) : IOException(message)

/**
 * Concrete OpenRouter MVP Implementation for nvidia/nemotron-3-nano-omni-30b-a3b-reasoning:free
 * This is the ONLY class that knows about OpenRouter's request/response shape.
 */
class OpenRouterNemotronOmniProvider(
    private val context: Context? = null,
    private val apiKeyOverride: String? = null
) : InferenceProvider {

    override val providerId: String = "openrouter-nemotron-omni"
    override val isOffline: Boolean = false

    private val client = OkHttpClient.Builder()
        .connectTimeout(InferenceConfig.REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(InferenceConfig.REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(InferenceConfig.REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    private fun resolveApiKey(): String {
        if (!apiKeyOverride.isNullOrBlank()) return apiKeyOverride
        if (context != null) {
            val prefs = context.getSharedPreferences("lendy_security_prefs", Context.MODE_PRIVATE)
            val savedKey = prefs.getString("openrouter_api_key", null)
            if (!savedKey.isNullOrBlank()) return savedKey
        }
        // Check BuildConfig or system property
        return try {
            val field = BuildConfig::class.java.getField("OPENROUTER_API_KEY")
            field.get(null) as? String ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    override suspend fun transcribeAndExtract(
        audioBytes: ByteArray,
        audioFormat: AudioFormat,
        promptContext: PromptContext
    ): String = withContext(Dispatchers.IO) {
        val apiKey = resolveApiKey()
        val systemPrompt = PromptBuilder.buildSystemPrompt(
            products = promptContext.products,
            customers = promptContext.recentCustomers
        )

        val audioBase64 = Base64.encodeToString(audioBytes, Base64.NO_WRAP)
        val formatStr = when (audioFormat) {
            AudioFormat.WAV_16K_MONO -> "wav"
            AudioFormat.PCM_16K_MONO -> "pcm"
        }

        // Build OpenRouter Audio Chat Completion Payload
        val requestJson = JSONObject().apply {
            put("model", InferenceConfig.MODEL_ID)
            put("temperature", 0.1)
            put("max_tokens", 800)
            put("reasoning", JSONObject().put("enabled", false))

            val messages = JSONArray().apply {
                // System message
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                // User message with input_audio
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", JSONArray().apply {
                        put(JSONObject().apply {
                            put("type", "input_audio")
                            put("input_audio", JSONObject().apply {
                                put("data", audioBase64)
                                put("format", formatStr)
                            })
                        })
                    })
                })
            }
            put("messages", messages)
        }

        executeWithRetry(requestJson.toString(), apiKey)
    }

    override suspend fun extractFromText(
        transcript: String,
        promptContext: PromptContext
    ): String = withContext(Dispatchers.IO) {
        val apiKey = resolveApiKey()
        val systemPrompt = PromptBuilder.buildSystemPrompt(
            products = promptContext.products,
            customers = promptContext.recentCustomers
        )

        val requestJson = JSONObject().apply {
            put("model", InferenceConfig.MODEL_ID)
            put("temperature", 0.1)
            put("max_tokens", 800)
            put("reasoning", JSONObject().put("enabled", false))

            val messages = JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", "Shopkeeper utterance: \"$transcript\"")
                })
            }
            put("messages", messages)
        }

        executeWithRetry(requestJson.toString(), apiKey)
    }

    private suspend fun executeWithRetry(
        requestBodyString: String,
        apiKey: String,
        attempts: Int = 2
    ): String {
        var lastException: Exception? = null
        for (attempt in 1..attempts) {
            try {
                return performRequest(requestBodyString, apiKey)
            } catch (e: RateLimitException) {
                // Do not retry on rate limit
                throw e
            } catch (e: Exception) {
                lastException = e
                Log.w("OpenRouterProvider", "Inference attempt $attempt failed: ${e.message}")
                if (attempt == attempts) throw e
            }
        }
        throw lastException ?: IOException("Inference failed")
    }

    private fun performRequest(requestBodyString: String, apiKey: String): String {
        val mediaType = "application/json; charset=utf-8".toMediaType()
        val body = requestBodyString.toRequestBody(mediaType)

        val requestBuilder = Request.Builder()
            .url(InferenceConfig.OPENROUTER_API_URL)
            .post(body)
            .addHeader("Content-Type", "application/json")
            .addHeader("HTTP-Referer", "https://lendy.ai.studio")
            .addHeader("X-Title", "Lendy Shop Ledger")

        if (apiKey.isNotBlank()) {
            requestBuilder.addHeader("Authorization", "Bearer $apiKey")
        }

        val response = client.newCall(requestBuilder.build()).execute()
        val responseBody = response.body?.string().orEmpty()

        if (response.code == 429) {
            Log.e("OpenRouterProvider", "Rate limit hit (429): $responseBody")
            throw RateLimitException("Too many requests — try again in a moment")
        }

        if (!response.isSuccessful) {
            Log.e("OpenRouterProvider", "HTTP ${response.code}: $responseBody")
            throw IOException("OpenRouter error HTTP ${response.code}: $responseBody")
        }

        val json = JSONObject(responseBody)
        val choices = json.optJSONArray("choices")
        if (choices != null && choices.length() > 0) {
            val firstChoice = choices.getJSONObject(0)
            val message = firstChoice.optJSONObject("message")
            val content = message?.optString("content", "") ?: ""
            if (content.isNotBlank()) {
                return content
            }
        }

        return responseBody
    }
}
