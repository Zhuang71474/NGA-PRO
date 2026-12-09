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
        const val NGA_USER_AGENT = "Nga_Official/80023"
        val GBK: Charset = Charset.forName("GB18030")
    }

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun baseDomain(): String = domainProvider().trimEnd('/')

    suspend fun getUtf8(url: String, extraHeaders: Map<String, String> = emptyMap()): String =
        withContext(Dispatchers.IO) {
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", NGA_USER_AGENT)
            val cookie = cookieProvider()
            if (cookie.isNotBlank()) {
                builder.header("Cookie", cookie)
            }
            extraHeaders.forEach { (k, v) -> builder.header(k, v) }
            okHttpClient.newCall(builder.build()).execute().use { response ->
                val bytes = response.body?.bytes() ?: ByteArray(0)
                if (!response.isSuccessful && bytes.isEmpty()) {
                    throw IOException("HTTP ${response.code}: ${response.message}")
                }
                String(bytes, Charsets.UTF_8)
            }
        }

    suspend fun getGbk(url: String, extraHeaders: Map<String, String> = emptyMap()): String =
        withContext(Dispatchers.IO) {
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", NGA_USER_AGENT)
                .header("Accept-Charset", "GBK,utf-8;q=0.7,*;q=0.3")
            val cookie = cookieProvider()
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
        val cookie = cookieProvider()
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

    suspend fun postMultipart(
        url: String,
        multipartBody: MultipartBody
    ): String = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(url)
            .post(multipartBody)
            .header("User-Agent", NGA_USER_AGENT)
        val cookie = cookieProvider()
        if (cookie.isNotBlank()) {
            builder.header("Cookie", cookie)
        }
        okHttpClient.newCall(builder.build()).execute().use { response ->
            val bytes = response.body?.bytes() ?: ByteArray(0)
            String(bytes, GBK)
        }
    }
}
