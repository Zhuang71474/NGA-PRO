package com.zhuang.ngapro.core.network

import com.alibaba.fastjson.JSON
import com.alibaba.fastjson.JSONObject

/**
 * Parses NGA's standard web HTML page (`GET read.php?tid=...&page=...`) into the exact same
 * FastJson `JSONObject` structure produced by `__output=8`.
 *
 * Why this exists: NGA's PHP JSON (`__output=8/11`) and XML (`lite=xml`) serializers frequently
 * abort/truncate mid-stream (`unclosed str` / `END_DOCUMENT` inside `<content>`) when a post
 * contains certain GBK/Unicode characters or 4-byte emojis. Plain web HTML does NOT pass through
 * those broken serializers and renders every floor cleanly (the exact same strategy used by MNGA).
 */
object NgaWebHtmlParser {

    private val ERROR_INFO_REGEX = Regex("<!--msginfostart-->(.*?)<!--msginfoend-->", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val TITLE_TAG_REGEX = Regex("<title>(.*?)</title>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val HTML_TAG_REGEX = Regex("<[^>]+>")

    fun parseToRootObject(rawHtml: String, fallbackTid: Int = 0): JSONObject {
        ERROR_INFO_REGEX.find(rawHtml)?.groupValues?.get(1)?.let { errHtml ->
            val msg = NgaJsonCleaner.unescapeHtmlEntities(HTML_TAG_REGEX.replace(errHtml, " ")).trim()
            if (msg.isNotBlank()) throw IllegalStateException(msg)
        }

        val fid = captureJsInt(rawHtml, "__CURRENT_FID")
        val tid = captureJsInt(rawHtml, "__CURRENT_TID").takeIf { it != 0 } ?: fallbackTid

        // Extract __U from commonui.userInfo.setAll({...})
        val uObj = extractCallArgument(rawHtml, "commonui.userInfo.setAll(")?.let { arg ->
            runCatching {
                JSON.parseObject(NgaJsonCleaner.cleanRawJson(arg))
            }.getOrNull()
        } ?: JSONObject()

        // Extract per-floor metadata from commonui.postArg.proc(...)
        val rObj = JSONObject()
        val procCalls = extractAllCalls(rawHtml, "commonui.postArg.proc(")
        var rowIndex = 0
        var opAuthorId = 0
        var opAuthorName = ""
        var threadSubject = ""

        for (callBody in procCalls) {
            val args = splitJsArguments(callBody)
            if (args.size < 20) continue
            val keyStr = unquoteJs(args[0])
            val lou = keyStr.toIntOrNull() ?: continue // Skip auxiliary comment/hot-reply proc calls

            val pid = unquoteJs(args[10]).toIntOrNull() ?: 0
            val authorId = unquoteJs(args[13]).toIntOrNull() ?: 0
            val timestamp = unquoteJs(args[14]).toLongOrNull() ?: 0L
            val scoreParts = unquoteJs(args[15]).split(",").map { it.trim().toIntOrNull() ?: 0 }
            val score = scoreParts.getOrElse(1) { 0 }
            val score2 = scoreParts.getOrElse(2) { 0 }
            val fromClient = unquoteJs(args[19])

            val content = extractElementInnerHtml(rawHtml, "postcontent$lou")
            val subject = stripSimpleTags(extractElementInnerHtml(rawHtml, "postsubject$lou"))
            val postDate = stripSimpleTags(extractElementInnerHtml(rawHtml, "postdate$lou"))

            if (lou == 0) {
                opAuthorId = authorId
                opAuthorName = uObj.getJSONObject(authorId.toString())?.getString("username").orEmpty()
                if (subject.isNotBlank()) threadSubject = subject
            }

            val rowJson = JSONObject().apply {
                put("pid", pid)
                put("tid", tid)
                put("fid", fid)
                put("lou", lou)
                put("authorid", authorId)
                put("postdatetimestamp", timestamp)
                put("postdate", postDate)
                put("score", score)
                put("score_2", score2)
                put("from_client", fromClient)
                put("subject", subject)
                put("content", content)
            }
            rObj[(rowIndex++).toString()] = rowJson
        }

        if (rowIndex == 0) {
            throw IllegalStateException("HTML 页面中未解析到楼层数据")
        }

        if (threadSubject.isBlank()) {
            val pageTitle = TITLE_TAG_REGEX.find(rawHtml)?.groupValues?.get(1).orEmpty()
            threadSubject = NgaJsonCleaner.unescapeHtmlEntities(pageTitle)
                .replace(Regex("\\s*NGA玩家社区.*$"), "")
                .trim()
        }

        // Pagination from `var __PAGE = {0:'...',1:totalRows,2:page,3:perPage}`
        val (totalRows, rowsPerPage) = extractPageMeta(rawHtml, rowIndex)

        val tObj = JSONObject().apply {
            put("tid", tid)
            put("fid", fid)
            put("subject", threadSubject)
            put("authorid", opAuthorId)
            put("author", opAuthorName)
        }
        val dataObj = JSONObject().apply {
            put("__T", tObj)
            put("__U", uObj)
            put("__R", rObj)
            put("__ROWS", totalRows)
            put("__R__ROWS", rowIndex)
            put("__R__ROWS_PAGE", rowsPerPage)
        }
        return JSONObject().apply { put("data", dataObj) }
    }

    private fun captureJsInt(html: String, varName: String): Int {
        val m = Regex("""\b$varName\s*=\s*['"]?(-?\d+)['"]?""").find(html)
        return m?.groupValues?.get(1)?.toIntOrNull() ?: 0
    }

    private fun extractPageMeta(html: String, fallbackCount: Int): Pair<Int, Int> {
        val idx = html.indexOf("var __PAGE")
        if (idx >= 0) {
            val slice = html.substring(idx, (idx + 240).coerceAtMost(html.length))
            val total = Regex("""1\s*:\s*(\d+)""").find(slice)?.groupValues?.get(1)?.toIntOrNull()
            val perPage = Regex("""3\s*:\s*(\d+)""").find(slice)?.groupValues?.get(1)?.toIntOrNull()
            if (total != null && total > 0) {
                return total to (perPage?.takeIf { it > 0 } ?: 20)
            }
        }
        return fallbackCount to 20
    }

    private fun extractElementInnerHtml(html: String, elementId: String): String {
        val idRegex = Regex("""<([a-zA-Z0-9]+)\b[^>]*\bid\s*=\s*['"]$elementId['"][^>]*>""", RegexOption.IGNORE_CASE)
        val match = idRegex.find(html) ?: return ""
        val tagName = match.groupValues[1]
        val contentStart = match.range.last + 1
        val closeTag = "</$tagName>"
        val openPrefix = "<$tagName"
        var depth = 1
        var pos = contentStart
        while (pos < html.length && depth > 0) {
            val nextClose = html.indexOf(closeTag, pos, ignoreCase = true)
            if (nextClose < 0) return html.substring(contentStart).take(8000)
            val nextOpen = html.indexOf(openPrefix, pos, ignoreCase = true)
            if (nextOpen in 0 until nextClose) {
                val afterTag = html.getOrNull(nextOpen + openPrefix.length)
                if (afterTag == ' ' || afterTag == '>' || afterTag == '\t' || afterTag == '\n') {
                    depth++
                }
                pos = nextOpen + openPrefix.length
            } else {
                depth--
                if (depth == 0) {
                    return html.substring(contentStart, nextClose)
                }
                pos = nextClose + closeTag.length
            }
        }
        return ""
    }

    private fun stripSimpleTags(html: String): String =
        NgaJsonCleaner.unescapeHtmlEntities(HTML_TAG_REGEX.replace(html, "")).trim()

    private fun extractCallArgument(source: String, marker: String): String? =
        extractAllCalls(source, marker, maxCount = 1).firstOrNull()

    private fun extractAllCalls(source: String, marker: String, maxCount: Int = 64): List<String> {
        val results = mutableListOf<String>()
        var searchFrom = 0
        while (results.size < maxCount) {
            val idx = source.indexOf(marker, searchFrom)
            if (idx < 0) break
            val start = idx + marker.length
            var depth = 1
            var inQuote: Char? = null
            var escaped = false
            var pos = start
            while (pos < source.length && depth > 0) {
                val ch = source[pos]
                if (inQuote != null) {
                    if (escaped) {
                        escaped = false
                    } else if (ch == '\\') {
                        escaped = true
                    } else if (ch == inQuote) {
                        inQuote = null
                    }
                } else {
                    when (ch) {
                        '\'', '"' -> inQuote = ch
                        '(' -> depth++
                        ')' -> depth--
                    }
                }
                pos++
            }
            if (depth == 0) {
                results.add(source.substring(start, pos - 1))
                searchFrom = pos
            } else {
                break
            }
        }
        return results
    }

    private fun splitJsArguments(rawArgs: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuote: Char? = null
        var escaped = false
        var depth = 0
        for (ch in rawArgs) {
            if (inQuote != null) {
                cur.append(ch)
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == inQuote) {
                    inQuote = null
                }
                continue
            }
            when (ch) {
                '\'', '"' -> {
                    inQuote = ch
                    cur.append(ch)
                }
                '(', '[', '{' -> {
                    depth++
                    cur.append(ch)
                }
                ')', ']', '}' -> {
                    if (depth > 0) depth--
                    cur.append(ch)
                }
                ',' -> {
                    if (depth == 0) {
                        out.add(cur.toString().trim())
                        cur.setLength(0)
                    } else {
                        cur.append(ch)
                    }
                }
                else -> cur.append(ch)
            }
        }
        if (cur.isNotEmpty() || out.isNotEmpty()) {
            out.add(cur.toString().trim())
        }
        return out
    }

    private fun unquoteJs(token: String): String {
        val t = token.trim()
        if (t.length >= 2 && ((t.startsWith("'") && t.endsWith("'")) || (t.startsWith("\"") && t.endsWith("\"")))) {
            return t.substring(1, t.length - 1)
                .replace("\\'", "'")
                .replace("\\\"", "\"")
                .replace("\\\\", "\\")
        }
        return if (t == "null" || t == "undefined") "" else t
    }
}
