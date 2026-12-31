package com.safetyaza.vpn.data

import com.safetyaza.vpn.model.VlessConfig
import com.safetyaza.vpn.parser.VlessParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object SubscriptionFetcher {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun fetch(subscriptionUrl: String): Result<List<VlessConfig>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = subscriptionUrl.trim()
                require(url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
                    "Ссылка подписки должна начинаться с http:// или https://"
                }

                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "v2rayNG/1.9.0")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Сервер подписки вернул ошибку HTTP ${response.code}")
                    }
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) {
                        throw IllegalStateException("Сервер подписки вернул пустой ответ")
                    }
                    val profiles = VlessParser.parseSubscriptionPayload(body)
                    if (profiles.isEmpty()) {
                        throw IllegalStateException("В подписке не найдено ни одного ключа vless://")
                    }
                    profiles
                }
            }
        }
}
