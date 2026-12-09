package com.zhuang.ngapro.core.network

import com.zhuang.ngapro.core.data.model.FloorItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class AiSummaryClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun summarizeThread(
        baseUrl: String,
        apiKey: String,
        model: String,
        subject: String,
        floors: List<FloorItem>
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (baseUrl.isBlank() || model.isBlank()) {
                throw IllegalStateException("请先在「我的 -> PRO设置 -> AI长帖总结」中填写 API 地址与模型名称")
            }
            val endpoint = baseUrl.trimEnd('/') + "/chat/completions"

            val transcript = buildString {
                appendLine("帖子标题：$subject")
                appendLine("以下是主楼与主要回复（已节选）：")
                floors.take(25).forEach { floor ->
                    val label = if (floor.lou == 0) "主楼(楼主)" else "${floor.lou}楼"
                    val clean = floor.content
                        .replace(Regex("\\[.*?]"), " ")
                        .replace(Regex("<.*?>"), " ")
                        .replace(Regex("\\s+"), " ")
                        .trim()
                        .take(350)
                    appendLine("[$label ${floor.author} 👍${floor.score}]: $clean")
                }
            }.take(9000)

            val payload = buildJsonObject {
                put("model", model.trim())
                put("temperature", 0.3)
                put("messages", buildJsonArray {
                    add(buildJsonObject {
                        put("role", "system")
                        put(
                            "content",
                            "你是 NGA 资深社区助手。请用简洁清晰的中文总结以下长帖，按如下结构输出：\n" +
                                "1. 一句话吃瓜/核心结论\n" +
                                "2. 楼主核心诉求与事实要点\n" +
                                "3. 评论区主流观点与争议焦点\n" +
                                "4. 值得一看的高价值楼层（标明楼层号）"
                        )
                    })
                    add(buildJsonObject {
                        put("role", "user")
                        put("content", transcript)
                    })
                })
            }.toString()

            val reqBuilder = Request.Builder()
                .url(endpoint)
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            if (apiKey.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer ${apiKey.trim()}")
            }

            client.newCall(reqBuilder.build()).execute().use { resp ->
                val respText = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IOException("AI 接口返回 HTTP ${resp.code}: ${respText.take(200)}")
                }
                val root = json.parseToJsonElement(respText).jsonObject
                root["choices"]?.jsonArray?.firstOrNull()
                    ?.jsonObject?.get("message")
                    ?.jsonObject?.get("content")
                    ?.jsonPrimitive?.contentOrNull
                    ?.trim()
                    ?: throw IllegalStateException("AI 返回内容为空")
            }
        }
    }
}
