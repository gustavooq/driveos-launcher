package com.driveos.launcher.data.license

import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class SupabaseRemoteLicenseClient(
    private val endpointUrl: String,
    private val apiKey: String = ""
) : RemoteLicenseClient {

    override suspend fun validateKey(rawKey: String, deviceId: String): LicenseActivationResult =
        withContext(Dispatchers.IO) {
            val urlStr = endpointUrl.trim()
            if (urlStr.isEmpty()) {
                return@withContext LicenseActivationResult.Invalid(
                    "Chave inválida. Verifique o código ou adquira sua licença PRO pelo WhatsApp."
                )
            }

            var connection: HttpURLConnection? = null
            try {
                connection = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Accept", "application/json")
                    if (apiKey.isNotBlank()) {
                        setRequestProperty("apikey", apiKey.trim())
                        setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
                    }
                }

                val payload = JSONObject().apply {
                    put("key", rawKey.trim())
                    put("deviceId", deviceId)
                    put("device_id", deviceId)
                    put("device_model", "${Build.MANUFACTURER} ${Build.MODEL}".trim())
                }.toString()

                connection.outputStream.use { out ->
                    out.write(payload.toByteArray(Charsets.UTF_8))
                }

                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                parseActivationResponse(code, body, deviceId)
            } catch (_: IOException) {
                LicenseActivationResult.NetworkError(
                    "Sem conexão com a internet. Conecte ao Wi-Fi para validar sua licença."
                )
            } catch (_: Exception) {
                LicenseActivationResult.NetworkError(
                    "Não foi possível validar a licença agora. Tente novamente."
                )
            } finally {
                connection?.disconnect()
            }
        }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 8_000

        internal fun parseActivationResponse(
            httpCode: Int,
            body: String,
            deviceId: String
        ): LicenseActivationResult {
            val json = runCatching { JSONObject(body) }.getOrNull()
            if (json != null && httpCode in 200..299 &&
                (json.optBoolean("ok", false) || json.optBoolean("valid", false))
            ) {
                val rawTier = json.optString("tier", json.optString("plan", LicenseTier.PRO.name))
                val tier = LicenseTier.fromName(rawTier)
                val resolvedTier = if (tier == LicenseTier.FREE) LicenseTier.PRO else tier
                val activatedAt = json.optLong("activatedAtEpochMs", System.currentTimeMillis())
                    .takeIf { it > 0L } ?: System.currentTimeMillis()
                val rawExp = when {
                    json.has("expires_at_ms") && !json.isNull("expires_at_ms") -> json.optLong("expires_at_ms", 0L)
                    json.has("expiresAtEpochMs") && !json.isNull("expiresAtEpochMs") -> json.optLong("expiresAtEpochMs", 0L)
                    else -> 0L
                }
                val expiresAt = rawExp.takeIf { it > 0L }
                return LicenseActivationResult.Activated(
                    LicenseState(
                        tier = resolvedTier,
                        maskedKey = null,
                        activatedAtEpochMs = activatedAt,
                        expiresAtEpochMs = expiresAt,
                        source = LicenseSource.REMOTE_CACHE,
                        deviceId = deviceId
                    )
                )
            }

            val serverError = json?.optString("error")?.takeIf { it.isNotBlank() }
                ?: json?.optString("message")?.takeIf { it.isNotBlank() }
            if (httpCode in 200..499 && !serverError.isNullOrBlank()) {
                return LicenseActivationResult.Invalid(serverError)
            }
            if (httpCode in 400..499) {
                return LicenseActivationResult.Invalid(
                    serverError ?: "Chave inválida ou limite de aparelhos atingido."
                )
            }
            return LicenseActivationResult.NetworkError(
                serverError ?: "Servidor de licenças indisponível no momento (HTTP $httpCode)."
            )
        }
    }
}
