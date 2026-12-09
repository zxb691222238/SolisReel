package com.solisreel.android

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.UUID

data class UcTvQrSession(
val reqId: String,
val deviceId: String,
val queryToken: String,
val qrData: String,
)
object UcTvOAuth {
    private const val CLIENT_ID = "5acf882d27b74502b7040b0c65519aa7"
    private const val SIGN_SECRET_SUFFIX = "&l3srvtd7p42l0d0x1u8d7yc8ye9kki4d"
    private const val UA = "Mozilla/5.0 (Linux; U; Android 12; zh-cn; V2238A Build/V417IR) AppleWebKit/533.1 (KHTML, like Gecko) Mobile Safari/533.1"

    private const val UC_OAUTH_HOST = "open-api-drive" + ".uc.cn"
    private const val AUTHORIZE_URL = "https://" + UC_OAUTH_HOST + "/oauth/authorize"
    private const val CODE_URL = "https://" + UC_OAUTH_HOST + "/oauth/code"
    private const val EXTSCREEN_HOST = "api" + ".extscreen.com"
    private const val EXCHANGE_URL = "http://" + EXTSCREEN_HOST + "/ucdrive/token"

    private const val APP_VER = "1.6.8"
    private const val DEVICE_BRAND = "Xiaomi"
    private const val PLATFORM = "tv"
    private const val DEVICE_NAME = "22081212C"
    private const val DEVICE_MODEL = "22081212C"
    private const val BUILD_DEVICE = "star2qltechn"
    private const val BUILD_PRODUCT = "22081212C"
    private const val DEVICE_GPU = "Adreno (TM) 640"
    private const val CHANNEL = "UCTVOFFICIALWEB"

    fun create(): Result<UcTvQrSession> = runCatching {
        val tm = System.currentTimeMillis()
        val reqId = UUID.randomUUID().toString()
        val deviceId = md5Hex(tm.toString())

        val queryParams = linkedMapOf(
            "req_id" to reqId,
            "access_token" to "",
            "app_ver" to APP_VER,
            "device_id" to deviceId,
            "device_brand" to DEVICE_BRAND,
            "platform" to PLATFORM,
            "device_name" to DEVICE_NAME,
            "device_model" to DEVICE_MODEL,
            "build_device" to BUILD_DEVICE,
            "build_product" to BUILD_PRODUCT,
            "device_gpu" to DEVICE_GPU,
            "activity_rect" to "{}",
            "channel" to CHANNEL,
            "auth_type" to "code",
            "client_id" to CLIENT_ID,
            "scope" to "netdisk",
            "qrcode" to "1",
            "qr_width" to "460",
            "qr_height" to "460",
        )

        val headers = mapOf(
            "User-Agent" to UA,
            "x-pan-tm" to tm.toString(),
            "x-pan-token" to sign("GET", "/oauth/authorize", tm),
            "Content-Type" to "text/plain;charset=UTF-8",
            "x-pan-client-id" to CLIENT_ID,
        )

        val raw = httpGet(buildUrl(AUTHORIZE_URL, queryParams), headers)
        val json = JSONObject(raw)
        val status = json.optInt("status", -1)
        val qrData = json.optString("qr_data", "").replace(Regex("[\\r\\n]"), "")
        val queryToken = json.optString("query_token", "")

        check(status == 0 && qrData.isNotEmpty() && queryToken.isNotEmpty()) {
            val errorInfo = json.optString("error_info", "")
            val message = json.optString("message", "")
            "UC TV QR create failed: status=$status ${errorInfo.ifEmpty { message }}".trim()
        }

        UcTvQrSession(
            reqId = reqId,
            deviceId = deviceId,
            queryToken = queryToken,
            qrData = qrData,
        )
    }

    fun poll(session: UcTvQrSession): UcTvPollResult {
        return try {
            val tm = System.currentTimeMillis()
            val queryParams = linkedMapOf(
                "req_id" to session.reqId,
                "access_token" to "",
                "app_ver" to APP_VER,
                "device_id" to session.deviceId,
                "device_brand" to DEVICE_BRAND,
                "platform" to PLATFORM,
                "device_name" to DEVICE_NAME,
                "device_model" to DEVICE_MODEL,
                "build_device" to BUILD_DEVICE,
                "build_product" to BUILD_PRODUCT,
                "device_gpu" to DEVICE_GPU,
                "activity_rect" to "{}",
                "channel" to CHANNEL,
                "client_id" to CLIENT_ID,
                "scope" to "netdisk",
                "query_token" to session.queryToken,
            )

            val headers = mapOf(
                "User-Agent" to UA,
                "x-pan-tm" to tm.toString(),
                "x-pan-token" to sign("GET", "/oauth/code", tm),
                "Content-Type" to "text/plain;charset=UTF-8",
                "x-pan-client-id" to CLIENT_ID,
            )

            val raw = httpGet(buildUrl(CODE_URL, queryParams), headers)
            val json = JSONObject(raw)
            val status = json.optInt("status", -1)
            val code = json.optString("code", "")

            if (status == 0 && code.isNotEmpty()) {
                return UcTvPollResult.Authorized(code)
            }

            val errno = json.optInt("errno", -1)
            val errorInfo = json.optString("error_info", "")
            val message = json.optString("message", "")
            val combined = "$errorInfo $message"

            when {
                errno == 11003 || combined.contains("未确认") -> UcTvPollResult.Pending
                combined.contains("过期") || combined.contains("失效") -> UcTvPollResult.Expired
                else -> UcTvPollResult.Error(
                    errorInfo.ifEmpty { message.ifEmpty { "Poll failed: status=$status, errno=$errno" } }
                )
            }
        } catch (e: Exception) {
            UcTvPollResult.Error(e.message ?: "Poll request failed")
        }
    }    fun exchange(session: UcTvQrSession, code: String): Result<String> = runCatching {
        val body = JSONObject().apply {
            put("req_id", session.reqId)
            put("app_ver", APP_VER)
            put("device_id", session.deviceId)
            put("device_brand", DEVICE_BRAND)
            put("platform", PLATFORM)
            put("device_name", DEVICE_NAME)
            put("device_model", DEVICE_MODEL)
            put("build_device", BUILD_DEVICE)
            put("build_product", BUILD_PRODUCT)
            put("device_gpu", DEVICE_GPU)
            put("activity_rect", "%7B%7D")
            put("channel", CHANNEL)
            put("code", code)
        }.toString()

        val headers = mapOf(
            "User-Agent" to UA,
            "Content-Type" to "application/json; charset=UTF-8",
        )

        val raw = httpPostJson(EXCHANGE_URL, body, headers)
        val json = JSONObject(raw)
        val data = json.optJSONObject("data")
        val accessToken = data?.optString("access_token", "").orEmpty()
        val refreshToken = data?.optString("refresh_token", "").orEmpty()

        check(accessToken.isNotEmpty() && refreshToken.isNotEmpty()) {
            val message = json.optString("message", "")
            "UC TV token exchange failed: ${message.ifEmpty { raw }}"
        }

        raw
    }

    private fun sign(method: String, path: String, tm: Long): String {
        return sha256Hex("$method&$path&$tm$SIGN_SECRET_SUFFIX")
    }

    private fun md5Hex(input: String): String = digestHex("MD5", input)

    private fun sha256Hex(input: String): String = digestHex("SHA-256", input)

    private fun digestHex(algorithm: String, input: String): String {
        val bytes = MessageDigest.getInstance(algorithm).digest(input.toByteArray(Charsets.UTF_8))
        return buildString(bytes.size * 2) {
            for (b in bytes) {
                val v = b.toInt() and 0xFF
                append(HEX_CHARS[v ushr 4])
                append(HEX_CHARS[v and 0x0F])
            }
        }
    }

    private val HEX_CHARS = "0123456789abcdef".toCharArray()

    private fun buildUrl(baseUrl: String, params: Map<String, String>): String {
        val query = params.entries.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }
        return "$baseUrl?$query"
    }

    private fun httpGet(urlStr: String, headers: Map<String, String>): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 15_000
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return readResponse(conn)
    }

    private fun httpPostJson(urlStr: String, jsonBody: String, headers: Map<String, String>): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 15_000
            readTimeout = 15_000
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
            writer.write(jsonBody)
            writer.flush()
        }
        return readResponse(conn)
    }

    private fun readResponse(conn: HttpURLConnection): String {
        return try {
            val stream = if (conn.responseCode in 200..299) {
                conn.inputStream
            } else {
                conn.errorStream ?: conn.inputStream
            }
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}



sealed class UcTvPollResult {
data class Authorized(val code: String) : UcTvPollResult()
object Pending : UcTvPollResult()
object Expired : UcTvPollResult()
data class Error(val message: String) : UcTvPollResult()
}

