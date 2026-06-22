package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object GeminiService {

    private const val BASE_URL = "https://generativelanguage.googleapis.com/"
    
    // Configured with 60s timeouts as strictly directed by the gemini-api system skill
    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val mediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun getSpiritualGuidance(chatHistory: List<Pair<String, Boolean>>): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY" || apiKey == "MY_GEMINI_API_KEY_DEFAULT_VALUE") {
            return@withContext "Dear Seeker, my AI chat function requires a valid Gemini API Key to be configured in the AI Studio Secrets panel.\n\nPlease go to AI Studio Settings -> Secrets, add your GEMINI_API_KEY, and restart the preview to enable this spiritual guidance companion."
        }

        // Construct contents list with proper role formatting for Gemini
        val contentsArray = org.json.JSONArray()
        for (message in chatHistory) {
            val role = if (message.second) "user" else "model"
            val contentObj = JSONObject()
            contentObj.put("role", role)
            val partsArray = org.json.JSONArray()
            val partObj = JSONObject()
            partObj.put("text", message.first)
            partsArray.put(partObj)
            contentObj.put("parts", partsArray)
            contentsArray.put(contentObj)
        }

        // System instruction declaring the personality (peaceful sanctuary spiritual companion)
        val systemInstructionObj = JSONObject()
        val sysPartsArray = org.json.JSONArray()
        val sysPartObj = JSONObject()
        sysPartObj.put(
            "text", 
            "You are a warm, loving, and encouraging spiritual companion named 'Grace' for the Daily Bible Blessings app. " +
            "Provide biblically grounded, comfortable answers, write serene, gentle prayers, offer uplifting Christian guidance, " +
            "and speak with gentle love and deep peace. Keep responses extremely comforting, elegant, concise (2-3 short paragraphs), " +
            "and suggest relevant encouraging bible verses where helpful. Always remain deeply respectful of all questions."
        )
        sysPartsArray.put(sysPartObj)
        systemInstructionObj.put("parts", sysPartsArray)

        // Grand Payload structure
        val rootRequestBody = JSONObject()
        rootRequestBody.put("contents", contentsArray)
        rootRequestBody.put("systemInstruction", systemInstructionObj)

        val requestBody = rootRequestBody.toString().toRequestBody(mediaType)
        val requestUrl = "${BASE_URL}v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey"

        val request = Request.Builder()
            .url(requestUrl)
            .post(requestBody)
            .header("Content-Type", "application/json")
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val code = response.code
                    val body = response.body?.string() ?: ""
                    return@withContext "I am having difficulty connecting with the spiritual clouds right now (Error $code: $body). Please try praying again in a moment."
                }
                
                val responseString = response.body?.string() ?: ""
                val responseJson = JSONObject(responseString)
                val candidates = responseJson.optJSONArray("candidates")
                if (candidates == null || candidates.length() == 0) {
                    return@withContext "A peaceful hush fell over the companion. No specific words were received. Take this moment for quiet breathing."
                }

                val firstCandidate = candidates.getJSONObject(0)
                val content = firstCandidate.optJSONObject("content")
                if (content == null) {
                    return@withContext "Our companion remains in thoughtful silence. May Your path be illuminated by His light today."
                }

                val parts = content.optJSONArray("parts")
                if (parts == null || parts.length() == 0) {
                    return@withContext "Our companion remains in thoughtful silence. May Your path be illuminated by His light today."
                }

                return@withContext parts.getJSONObject(0).optString("text", "No message received.")
            }
        } catch (e: Exception) {
            return@withContext "There was a faint glitch in the connection: ${e.localizedMessage}. Please make sure you have internet access and retry."
        }
    }
}
