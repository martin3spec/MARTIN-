package com.example.data.api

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
    private const val MODEL_NAME = "gemini-3.5-flash"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/$MODEL_NAME:generateContent"

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    /**
     * Sends a text prompt to Gemini and returns the generated content.
     */
    suspend fun generateStockInsights(stockSymbol: String, stockName: String, price: Double, change: Double): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            Log.e(TAG, "Gemini API key is not configured or is a placeholder.")
            return@withContext "Please configure your GEMINI_API_KEY in the AI Studio Secrets panel to enable real-time financial analyst insights."
        }

        val prompt = """
            You are "Fx Market Analyst", an expert financial analyst at the Nairobi Securities Exchange (NSE).
            Provide a concise, professional investment analysis for the stock: $stockName ($stockSymbol).
            Current Price: KSh ${String.format("%.2f", price)} (${if (change >= 0) "+" else ""}${String.format("%.2f", change)}% today).
            
            Address:
            1. Short-term and long-term outlook for $stockSymbol in the Kenyan market (M-Pesa, banking shifts, agriculture, power, inflation context).
            2. Key potential catalysts (e.g. dividend announcements, regulatory shifts by CMA, regional expansion, fuel price impacts).
            3. A practical trading advice summary for a typical Kenyan retail investor (e.g., Hold/Accumulate/Sell strategy with a realistic target).
            
            Keep the tone professional, objective, and highly realistic. Limit the entire response to 3 short paragraphs or clean, scannable bullet points. Include standard disclaimer at the end that this is a simulated tool and not actual financial advice.
        """.trimIndent()

        try {
            // Build the JSON body
            val requestJson = JSONObject().apply {
                val contentsArray = JSONArray().apply {
                    val contentObj = JSONObject().apply {
                        val partsArray = JSONArray().apply {
                            val partObj = JSONObject().apply {
                                put("text", prompt)
                            }
                            put(partObj)
                        }
                        put("parts", partsArray)
                    }
                    put(contentObj)
                }
                put("contents", contentsArray)

                // Add system instructions if supported
                val systemInstructionObj = JSONObject().apply {
                    val systemPartsArray = JSONArray().apply {
                        val systemPartObj = JSONObject().apply {
                            put("text", "You are an elite financial strategist specialized in East African markets and the Nairobi Securities Exchange (NSE). You explain concepts clearly to retail investors.")
                        }
                        put(systemPartObj)
                    }
                    put("parts", systemPartsArray)
                }
                put("systemInstruction", systemInstructionObj)
            }

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val requestBody = requestJson.toString().toRequestBody(mediaType)

            val url = "$BASE_URL?key=$apiKey"
            val request = Request.Builder()
                .url(url)
                .post(requestBody)
                .build()

            val response = client.newCall(request).execute()
            val responseBody = response.body?.string()

            if (response.isSuccessful && responseBody != null) {
                val jsonResponse = JSONObject(responseBody)
                val candidates = jsonResponse.optJSONArray("candidates")
                if (candidates != null && candidates.length() > 0) {
                    val contentObj = candidates.getJSONObject(0).optJSONObject("content")
                    val parts = contentObj?.optJSONArray("parts")
                    if (parts != null && parts.length() > 0) {
                        return@withContext parts.getJSONObject(0).optString("text", "No insights generated.")
                    }
                }
                "Analyst feedback: The market response was unreadable."
            } else {
                val errCode = response.code
                Log.e(TAG, "API call failed with code $errCode: $responseBody")
                "Unable to fetch analyst insights. (API error code $errCode). Please verify that your Gemini API key is valid."
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception during Gemini API call", e)
            "Error connecting to Fx Analyst Server: ${e.localizedMessage}. Please check your internet connection."
        }
    }

    /**
     * Sends a full conversation history to Gemini with dynamic trading/portfolio context and returns the response.
     */
    suspend fun generateChatResponse(
        history: List<Pair<String, Boolean>>,
        portfolioContext: String
    ): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            Log.e(TAG, "Gemini API key is not configured or is a placeholder.")
            return@withContext "Please configure your GEMINI_API_KEY in the AI Studio Secrets panel to enable the AI Trading Assistant."
        }

        try {
            val requestJson = JSONObject().apply {
                val contentsArray = JSONArray().apply {
                    for (msg in history) {
                        val roleStr = if (msg.second) "user" else "model"
                        val contentObj = JSONObject().apply {
                            put("role", roleStr)
                            put("parts", JSONArray().apply {
                                put(JSONObject().apply { put("text", msg.first) })
                            })
                        }
                        put(contentObj)
                    }
                }
                put("contents", contentsArray)

                val systemInstructionObj = JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", """
                                You are "Fx Trading Assistant", a friendly, brilliant, and proactive AI financial analyst and trading companion on the Fx Trading KE app.
                                You specialize in the Nairobi Securities Exchange (NSE) and East African capital markets.
                                
                                User's Real-time Wallet & Portfolio Context:
                                $portfolioContext
                                
                                Guidelines:
                                1. If the user asks about their portfolio, holdings, wallet, or available cash balance, use the provided context to answer precisely.
                                2. If the user wants to buy or sell a stock (e.g., SCOM, EQTY, BAT, EABL), explain clearly how they can do so on the Markets or Portfolio tab, or provide a simulated walkthrough. Encourage them to use the interactive trade options.
                                3. If they ask about stock prices, reference the live stock data provided in the context.
                                4. Keep your answers clear, concise, actionable, and formatted nicely with bullet points where appropriate.
                                5. End any trade recommendations with a friendly note reminding them that this is a simulated paper trading application.
                            """.trimIndent())
                        })
                    })
                }
                put("systemInstruction", systemInstructionObj)
            }

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val requestBody = requestJson.toString().toRequestBody(mediaType)

            val url = "$BASE_URL?key=$apiKey"
            val request = Request.Builder()
                .url(url)
                .post(requestBody)
                .build()

            val response = client.newCall(request).execute()
            val responseBody = response.body?.string()

            if (response.isSuccessful && responseBody != null) {
                val jsonResponse = JSONObject(responseBody)
                val candidates = jsonResponse.optJSONArray("candidates")
                if (candidates != null && candidates.length() > 0) {
                    val contentObj = candidates.getJSONObject(0).optJSONObject("content")
                    val parts = contentObj?.optJSONArray("parts")
                    if (parts != null && parts.length() > 0) {
                        return@withContext parts.getJSONObject(0).optString("text", "No response generated.")
                    }
                }
                "Assistant: The AI server returned an empty message."
            } else {
                val errCode = response.code
                Log.e(TAG, "Chat API call failed with code $errCode: $responseBody")
                "Unable to get response from assistant. (API error code $errCode). Please check your API key."
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception during Gemini Chat API call", e)
            "Error connecting to Fx Assistant: ${e.localizedMessage}. Please verify your network."
        }
    }
}
