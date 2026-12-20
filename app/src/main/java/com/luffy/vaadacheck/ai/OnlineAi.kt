package com.luffy.vaadacheck.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.SystemClock
import android.util.Log
import com.luffy.vaadacheck.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * The online AI: open models on Groq's free plan (spec section 19). Used only with internet, with a key in the
 * build, and after the user said yes. Any problem gives null, and the app goes on with its fixed rules.
 */
class OnlineAi(context: Context) {
    /** False in a build without GROQ_API_KEY in local.properties, such as a fresh clone. */
    val configured = BuildConfig.GROQ_API_KEY.isNotEmpty()

    private val _connected = MutableStateFlow(false)
    /** The phone has working internet right now, not just Wi-Fi without a way out. */
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val watcher = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            _connected.value = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }
        override fun onLost(network: Network) { _connected.value = false }
    }.also(connectivity::registerDefaultNetworkCallback)

    fun close() = connectivity.unregisterNetworkCallback(watcher)

    /** The free plan counts requests per model, so when one model is used up the next one takes over. */
    private val restUntil = mutableMapOf<String, Long>()

    /** The raw reply, or null. Never logs the question or the reply. */
    suspend fun ask(instruction: String, user: String): String? = withContext(Dispatchers.IO) {
        for (model in MODELS) {
            if (SystemClock.elapsedRealtime() < (restUntil[model] ?: 0)) continue
            val start = SystemClock.elapsedRealtime()
            try {
                val (code, text, retryAfter) = post(model, instruction, user)
                Log.i(TAG, "Online AI: HTTP $code in ${SystemClock.elapsedRealtime() - start} ms")
                when (code) {
                    200 -> return@withContext JSONObject(text).getJSONArray("choices").getJSONObject(0)
                        .getJSONObject("message").getString("content")
                    401, 403 -> return@withContext null // the key was switched off: no other model will work
                    else -> restUntil[model] = SystemClock.elapsedRealtime() + (retryAfter ?: 60) * 1000
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // No way out to the internet or a broken reply: another model would wait just as long.
                Log.w(TAG, "Online AI failed: ${e.javaClass.simpleName}")
                return@withContext null
            }
        }
        null
    }

    private fun post(model: String, instruction: String, user: String): Triple<Int, String, Long?> {
        val body = JSONObject()
            .put("model", model)
            .put("temperature", 0.1)
            .put("max_completion_tokens", 900)
            .put("reasoning_effort", if (model.startsWith("qwen")) "none" else "low")
            .put("response_format", JSONObject().put("type", "json_object"))
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", instruction))
                    .put(JSONObject().put("role", "user").put("content", user)),
            )
        val c = URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.connectTimeout = 4_000
            c.readTimeout = 8_000
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("Authorization", "Bearer ${BuildConfig.GROQ_API_KEY}")
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = c.responseCode
            val text = if (code == 200) c.inputStream.use { it.readBytes().decodeToString() } else ""
            return Triple(code, text, c.getHeaderField("retry-after")?.toDoubleOrNull()?.toLong())
        } finally {
            c.disconnect()
        }
    }

    private companion object {
        const val TAG = "VaadaCheck"
        // Checked on 20 Dec 2026 (console.groq.com/docs/rate-limits): each 10 requests a minute, 100 a day, for free.
        val MODELS = listOf("openai/gpt-oss-120b", "qwen/qwen3.8-27b", "openai/gpt-oss-20b")
    }
}
