package com.nichihab.app.ui.coach
import android.content.Context
import com.nichihab.app.ui.commercial.CommercialSecurityConfig
import kotlinx.coroutines.*
import org.json.*
import java.net.*
object CoachAiClient {
    suspend fun chat(context: Context, systemPrompt: String, userPrompt: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val key = CoachPrefs.getCustomApiKey(context).ifBlank { CommercialSecurityConfig.getNativeApiKey() }
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/${CommercialSecurityConfig.GLOBAL_MODEL}:generateContent?key=$key")
            val body = JSONObject().put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
                .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))))
            val conn = (url.openConnection() as HttpURLConnection).apply { requestMethod = "POST"; doOutput = true; connectTimeout = 15000; readTimeout = 25000; setRequestProperty("Content-Type", "application/json") }
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val resp = (if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream).bufferedReader().use { it.readText() }
            if (conn.responseCode !in 200..299) error("API ${conn.responseCode}: ${resp.take(140)}")
            JSONObject(resp).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text").trim()
        }
    }
}
