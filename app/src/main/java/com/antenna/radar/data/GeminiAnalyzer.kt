package com.antenna.radar.data

import com.antenna.radar.model.AntennaPaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GeminiAnalyzer {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .build()

    suspend fun analyzePaper(apiKey: String, paper: AntennaPaper): AntennaPaper = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext paper

        val prompt = """
            Ты эксперт по СВЧ-антеннам. Проанализируй публикацию и верни ТОЛЬКО JSON со следующими полями:
            - frequencyBand: диапазон частот (например, "28 GHz (Ka-band)")
            - gainDbi: коэффициент усиления (например, "14.2 dBi")
            - vswrOrS11: КСВН или S11 (например, "S11 < -15 dB")
            - substrate: материал подложки и εr (например, "Rogers RT/duroid 5880 (εr=2.2)")
            - antennaType: тип антенны (на русском, кратко)
            - aiSummary: 2 предложения на русском о ключевом инженерном решении и результате.

            Заголовок: ${paper.title}
            Аннотация: ${paper.abstractText.ifBlank { "Аннотация отсутствует" }}
        """.trimIndent()

        val payload = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().apply {
                put("parts", JSONArray().put(JSONObject().apply {
                    put("text", prompt)
                }))
            }))
            put("generationConfig", JSONObject().apply {
                put("responseMimeType", "application/json")
            })
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
        val req = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        try {
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) return@withContext paper
                val text = JSONObject(body)
                    .optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text", "")
                    .orEmpty()
                if (text.isBlank()) return@withContext paper

                val parsed = JSONObject(text)
                return@withContext paper.copy(
                    frequencyBand = parsed.optString("frequencyBand", paper.frequencyBand),
                    gainDbi = parsed.optString("gainDbi", paper.gainDbi),
                    vswrOrS11 = parsed.optString("vswrOrS11", paper.vswrOrS11),
                    substrate = parsed.optString("substrate", paper.substrate),
                    antennaType = parsed.optString("antennaType", paper.antennaType),
                    aiSummary = parsed.optString("aiSummary", "")
                )
            }
        } catch (_: Exception) {
            paper
        }
    }
}
