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
import java.util.concurrent.TimeUnit

class GeminiNluProvider(
    private val context: Context? = null,
    private val fallbackProvider: RuleBasedNluProvider = RuleBasedNluProvider()
) : InferenceProvider {

    override val providerId: String = "gemini-flash"
    override val isOffline: Boolean = false

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private fun resolveApiKey(): String {
        if (context != null) {
            val prefs = context.getSharedPreferences("lendy_security_prefs", Context.MODE_PRIVATE)
            val saved = prefs.getString("gemini_api_key", null)
            if (!saved.isNullOrBlank()) return saved
        }
        val key = BuildConfig.GEMINI_API_KEY
        return if (key.isNotEmpty() && key != "MY_GEMINI_API_KEY") key else ""
    }

    override suspend fun transcribeAndExtract(
        audioBytes: ByteArray,
        audioFormat: AudioFormat,
        promptContext: PromptContext
    ): String = withContext(Dispatchers.IO) {
        val apiKey = resolveApiKey()
        if (apiKey.isEmpty()) {
            return@withContext fallbackProvider.transcribeAndExtract(audioBytes, audioFormat, promptContext)
        }

        try {
            val systemPrompt = PromptBuilder.buildSystemPrompt(
                products = promptContext.products,
                customers = promptContext.recentCustomers
            )
            val audioBase64 = Base64.encodeToString(audioBytes, Base64.NO_WRAP)
            val mimeType = when (audioFormat) {
                AudioFormat.WAV_16K_MONO -> "audio/wav"
                AudioFormat.PCM_16K_MONO -> "audio/pcm"
            }

            val requestJson = JSONObject().apply {
                val contentsArray = JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply {
                                put("inlineData", JSONObject().apply {
                                    put("mimeType", mimeType)
                                    put("data", audioBase64)
                                })
                            })
                        })
                    })
                }
                put("contents", contentsArray)
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().put("text", systemPrompt))
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.1)
                })
            }

            val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
            val request = Request.Builder()
                .url(url)
                .post(requestJson.toString().toRequestBody("application/json".toMediaType()))
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                Log.w("GeminiNLU", "Gemini call failed with code: ${response.code}")
                return@withContext fallbackProvider.transcribeAndExtract(audioBytes, audioFormat, promptContext)
            }

            val bodyString = response.body?.string() ?: ""
            val responseObj = JSONObject(bodyString)
            val candidates = responseObj.optJSONArray("candidates")
            val candidate = candidates?.optJSONObject(0)
            val content = candidate?.optJSONObject("content")
            val parts = content?.optJSONArray("parts")
            val text = parts?.optJSONObject(0)?.optString("text") ?: ""

            if (text.isNotBlank()) text else bodyString
        } catch (e: Exception) {
            Log.e("GeminiNLU", "Gemini error: ${e.message}", e)
            fallbackProvider.transcribeAndExtract(audioBytes, audioFormat, promptContext)
        }
    }

    override suspend fun extractFromText(
        transcript: String,
        promptContext: PromptContext
    ): String = withContext(Dispatchers.IO) {
        val apiKey = resolveApiKey()
        if (apiKey.isEmpty()) {
            return@withContext fallbackProvider.extractFromText(transcript, promptContext)
        }

        try {
            val systemPrompt = PromptBuilder.buildSystemPrompt(
                products = promptContext.products,
                customers = promptContext.recentCustomers
            )

            val requestJson = JSONObject().apply {
                val contentsArray = JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().put("text", "Utterance: \"$transcript\""))
                        })
                    })
                }
                put("contents", contentsArray)
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().put("text", systemPrompt))
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.1)
                })
            }

            val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
            val request = Request.Builder()
                .url(url)
                .post(requestJson.toString().toRequestBody("application/json".toMediaType()))
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                Log.w("GeminiNLU", "Gemini call failed with code: ${response.code}, falling back to local NLU")
                return@withContext fallbackProvider.extractFromText(transcript, promptContext)
            }

            val bodyString = response.body?.string() ?: ""
            val responseObj = JSONObject(bodyString)
            val candidates = responseObj.optJSONArray("candidates")
            val candidate = candidates?.optJSONObject(0)
            val content = candidate?.optJSONObject("content")
            val parts = content?.optJSONArray("parts")
            val text = parts?.optJSONObject(0)?.optString("text") ?: ""

            if (text.isNotBlank()) text else bodyString
        } catch (e: Exception) {
            Log.e("GeminiNLU", "Error running Gemini NLU: ${e.message}", e)
            fallbackProvider.extractFromText(transcript, promptContext)
        }
    }
}
