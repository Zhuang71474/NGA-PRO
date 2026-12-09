package com.zhuang.ngapro.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.Charset
import java.util.concurrent.TimeUnit

class NgaHttpClient(
    private val cookieProvider: () -> String,
    private val domainProvider: () -> String
) {
    companion object {
        const val NGA_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15; V2408A) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        const val NGA_CLIENT_HEADER = "Nga_Official/90967"
        // Proven most robust UA for read.php (matches MNGA — avoids NGA's mobile JSON truncation)
        const val READ_WP_USER_AGENT = "NGA_WP_JW/(;WINDOWS)"
        val GBK: Charset = Charset.forName("GB18030")
        private val GUEST_JS_REGEX = Regex("guestJs=([^;\\s\"']+)")
    }

    fun activeCredentials(): Pair<String, String> {
        val parsed = PassportCookieParser.parse(cookieProvider())
        return parsed.uid to parsed.cid
    }

    @Volatile
    private var guestJsCookie: String = ""

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    fun baseDomain(): String = domainProvider().trimEnd('/')

    private fun buildCookieHeader(): String {
        val userCookie = cookieProvider().trim()
        val guest = guestJsCookie.trim()
        return when {
            userCookie.isNotBlank() && guest.isNotBlank() -> "$userCookie; guestJs=$guest"
            userCookie.isNotBlank() -> userCookie
            guest.isNotBlank() -> "guestJs=$guest"
            else -> ""
        }
    }

    private fun executeGetRaw(url: String, charset: Charset, extraHeaders: Map<String, String>): Pair<Int, String> {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", NGA_USER_AGENT)
            .header("X-User-Agent", NGA_CLIENT_HEADER)
            .header("Referer", "${baseDomain()}/")
            .header("Accept-Charset", "GBK,utf-8;q=0.7,*;q=0.3")
        val cookie = buildCookieHeader()
        if (cookie.isNotBlank()) {
            builder.header("Cookie", cookie)
        }
        extraHeaders.forEach { (k, v) -> builder.header(k, v) }
        okHttpClient.newCall(builder.build()).execute().use { response ->
            response.headers("Set-Cookie").forEach { sc ->
                GUEST_JS_REGEX.find(sc)?.groupValues?.get(1)?.let { guestJsCookie = it }
            }
            val bytes = response.body?.bytes() ?: ByteArray(0)
            val text = String(bytes, charset)
            // Capture inline JS guestJs cookie if NGA returns an anti-spider guest challenge
            if (text.contains("guestJs=")) {
                GUEST_JS_REGEX.find(text)?.groupValues?.get(1)?.let { guestJsCookie = it }
            }
            return response.code to text
        }
    }

    suspend fun getGbk(url: String, extraHeaders: Map<String, String> = emptyMap()): String =
        withContext(Dispatchers.IO) {
            val (code, text) = executeGetRaw(url, GBK, extraHeaders)
            if ((code == 403 || text.contains("guestJs=")) && guestJsCookie.isNotBlank()) {
                val (_, retryText) = executeGetRaw(url, GBK, extraHeaders)
                return@withContext retryText
            }
            if (code >= 400 && text.isBlank()) {
                throw IOException("HTTP $code")
            }
            text
        }

    suspend fun getUtf8(url: String, extraHeaders: Map<String, String> = emptyMap()): String =
        withContext(Dispatchers.IO) {
            val (code, text) = executeGetRaw(url, Charsets.UTF_8, extraHeaders)
            if ((code == 403 || text.contains("guestJs=")) && guestJsCookie.isNotBlank()) {
                val (_, retryText) = executeGetRaw(url, Charsets.UTF_8, extraHeaders)
                return@withContext retryText
            }
            if (code >= 400 && text.isBlank()) {
                throw IOException("HTTP $code")
            }
            text
        }

    suspend fun postFormGbk(
        url: String,
        rawEncodedBody: String,
        extraHeaders: Map<String, String> = emptyMap()
    ): String = withContext(Dispatchers.IO) {
        val body = rawEncodedBody.toByteArray(GBK)
            .toRequestBody("application/x-www-form-urlencoded; charset=GBK".toMediaType())
        val builder = Request.Builder()
            .url(url)
            .post(body)
            .header("User-Agent", NGA_USER_AGENT)
            .header("X-User-Agent", NGA_CLIENT_HEADER)
            .header("Referer", "${baseDomain()}/")
        val cookie = buildCookieHeader()
        if (cookie.isNotBlank()) {
            builder.header("Cookie", cookie)
        }
        extraHeaders.forEach { (k, v) -> builder.header(k, v) }
        okHttpClient.newCall(builder.build()).execute().use { response ->
            val bytes = response.body?.bytes() ?: ByteArray(0)
            if (!response.isSuccessful && bytes.isEmpty()) {
                throw IOException("HTTP ${response.code}: ${response.message}")
            }
            String(bytes, GBK)
        }
    }

    suspend fun postFormFieldsGbk(
        url: String,
        fields: Map<String, String>,
        extraHeaders: Map<String, String> = emptyMap()
    ): String {
        val encoded = fields.entries.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "GBK")}=${URLEncoder.encode(v, "GBK")}"
        }
        return postFormGbk(url, encoded, extraHeaders)
    }

    suspend fun postFormFieldsUtf8(
        url: String,
        fields: Map<String, String>,
        extraHeaders: Map<String, String> = emptyMap()
    ): String = withContext(Dispatchers.IO) {
        val encoded = fields.entries.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }
        val body = encoded.toByteArray(Charsets.UTF_8)
            .toRequestBody("application/x-www-form-urlencoded; charset=UTF-8".toMediaType())
        val builder = Request.Builder()
            .url(url)
            .post(body)
            .header("User-Agent", NGA_USER_AGENT)
            .header("X-User-Agent", NGA_CLIENT_HEADER)
            .header("Referer", "${baseDomain()}/")
        val cookie = buildCookieHeader()
        if (cookie.isNotBlank()) {
            builder.header("Cookie", cookie)
        }
        extraHeaders.forEach { (k, v) -> builder.header(k, v) }
        okHttpClient.newCall(builder.build()).execute().use { response ->
            val bytes = response.body?.bytes() ?: ByteArray(0)
            if (!response.isSuccessful && bytes.isEmpty()) {
                throw IOException("HTTP ${response.code}: ${response.message}")
            }
            val respCharset = response.body?.contentType()?.charset() ?: GBK
            String(bytes, respCharset)
        }
    }

    suspend fun postMultipart(
        url: String,
        multipartBody: MultipartBody
    ): String = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(url)
            .post(multipartBody)
            .header("User-Agent", NGA_USER_AGENT)
        val cookie = buildCookieHeader()
        if (cookie.isNotBlank()) {
            builder.header("Cookie", cookie)
        }
        okHttpClient.newCall(builder.build()).execute().use { response ->
            val bytes = response.body?.bytes() ?: ByteArray(0)
            String(bytes, GBK)
        }
    }
}
