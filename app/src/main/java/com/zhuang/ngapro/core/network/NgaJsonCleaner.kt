package com.zhuang.ngapro.core.network

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToLong

object NgaJsonCleaner {

    private const val ANONY_PREFIX = "甲乙丙丁戊己庚辛壬癸子丑寅卯辰巳午未申酉戌亥"
    private const val ANONY_SUFFIX =
        "王李张刘陈杨黄吴赵周徐孙马朱胡林郭何高罗郑梁谢宋唐许邓冯韩曹曾彭萧蔡潘田董袁于余叶蒋杜苏魏程吕丁沈任姚卢傅钟姜崔谭廖范汪陆金石戴贾韦夏邱方侯邹熊孟秦白江阎薛尹段雷黎史龙陶贺顾毛郝龚邵万钱严赖覃洪武莫孔汤向常温康施文牛樊葛邢安齐易乔伍庞颜倪庄聂章鲁岳翟殷詹申欧耿关兰焦俞左柳甘祝包宁尚符舒阮柯纪梅童凌毕单季裴霍涂成苗谷盛曲翁冉骆蓝路游辛靳管柴蒙鲍华喻祁蒲房滕屈饶解牟艾尤阳时穆农司卓古吉缪简车项连芦麦褚娄窦戚岑景党宫费卜冷晏席卫米柏宗瞿桂全佟应臧闵苟邬边卞姬师和仇栾隋商刁沙荣巫寇桑郎甄丛仲虞敖巩明佘池查麻苑迟邝"

    private val JS_COMMENT_TAG = Regex("/\\*\\\$js\\\$\\*/")
    private val PLUS_CONTENT = Regex("\"content\":\\+(\\d+)([,}])")
    private val PLUS_SUBJECT = Regex("\"subject\":\\+(\\d+)([,}])")
    private val LEADING_ZERO_CONTENT = Regex("\"content\":(0\\d+)([,}])")
    private val LEADING_ZERO_SUBJECT = Regex("\"subject\":(0\\d+)([,}])")
    private val LEADING_ZERO_AUTHOR = Regex("\"author\":(0\\d+)([,}])")
    private val BAD_ALTER_INFO = Regex("\"alterinfo\":\"\\[(\\w|\\s)+]\\s+\",")
    private val CONTROL_CHARS = Regex("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]")
    private val DICE_REGEX = Regex("\\[dice](.+?)\\[/dice]", RegexOption.IGNORE_CASE)

    /**
     * Proven upstream AndroidNGA pre-cleaning for FastJson.
     * Crucially NEVER runs structural regexes that could corrupt post text containing colons or commas!
     */
    fun cleanRawJson(raw: String): String {
        var js = raw.trim()
        if (js.startsWith("\uFEFF")) js = js.removePrefix("\uFEFF")
        if (js.startsWith("window.script_muti_get_var_store=")) {
            js = js.removePrefix("window.script_muti_get_var_store=")
        }
        val errIdx = js.indexOf("/*error fill content")
        if (errIdx > 0) {
            js = js.substring(0, errIdx)
        }
        js = js.replace(JS_COMMENT_TAG, "")
            .replace(PLUS_CONTENT, "\"content\":\"+$1\"$2")
            .replace(PLUS_SUBJECT, "\"subject\":\"+$1\"$2")
            .replace(LEADING_ZERO_CONTENT, "\"content\":\"$1\"$2")
            .replace(LEADING_ZERO_SUBJECT, "\"subject\":\"$1\"$2")
            .replace(LEADING_ZERO_AUTHOR, "\"author\":\"$1\"$2")
            .replace(BAD_ALTER_INFO, "")
            .trim()
        if (js.endsWith(";")) {
            js = js.dropLast(1).trim()
        }
        return escapeControlCharsInJsonStrings(js)
    }

    /**
     * Escapes raw unescaped control chars (\n, \r, \t, 0x00..0x1F) inside JSON double-quoted strings.
     * NGA's read.php frequently emits raw newlines inside signatures/honors/posts which cause
     * FastJson 1.1.72 to throw `JSONException: unclosed str`!
     */
    fun escapeControlCharsInJsonStrings(input: String): String {
        val sb = StringBuilder(input.length + 64)
        var inString = false
        var escaped = false
        for (ch in input) {
            if (!inString) {
                if (ch == '"') inString = true
                if (ch >= ' ' || ch == '\n' || ch == '\r' || ch == '\t') {
                    sb.append(ch)
                }
                continue
            }
            if (escaped) {
                escaped = false
                sb.append(ch)
                continue
            }
            when (ch) {
                '\\' -> {
                    escaped = true
                    sb.append(ch)
                }
                '"' -> {
                    inString = false
                    sb.append(ch)
                }
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch >= ' ') sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun decodeAnonymousName(rawAuthor: String): String {
        if (!rawAuthor.startsWith("#anony_") && !rawAuthor.startsWith("anony_")) {
            return rawAuthor
        }
        val clean = if (rawAuthor.startsWith("#")) rawAuthor else "#$rawAuthor"
        if (clean.length < 19) return "匿名用户"
        return runCatching {
            val sb = StringBuilder()
            var i = 6
            for (j in 0 until 6) {
                if (j == 0 || j == 3) {
                    val pos = clean.substring(i + 1, i + 2).toInt(16)
                        .coerceIn(0, ANONY_PREFIX.length - 1)
                    sb.append(ANONY_PREFIX[pos])
                } else {
                    val pos = clean.substring(i, i + 2).toInt(16)
                        .coerceIn(0, ANONY_SUFFIX.length - 1)
                    sb.append(ANONY_SUFFIX[pos])
                }
                i += 2
            }
            sb.toString()
        }.getOrElse { "匿名用户" }
    }

    fun resolveDiceRolls(content: String, authorId: Int, tid: Int, pid: Int): String {
        if (!content.contains("[dice]", ignoreCase = true)) return content
        val seedOffset = 2110032.0
        var rndSeed = (authorId.toDouble() + tid.toDouble() + pid.toDouble() +
            if (tid > 10246184 || pid > 200188932) seedOffset else 0.0)
        if (rndSeed == 0.0) rndSeed = 1337.0

        fun nextRnd(): Double {
            rndSeed = (rndSeed * 9301.0 + 49297.0) % 233280.0
            return rndSeed / 233280.0
        }

        return DICE_REGEX.replace(content) { match ->
            val expr = match.groupValues[1].trim()
            val parts = ("+$expr").split("+").filter { it.isNotBlank() }
            var total = 0L
            var overflow = false
            val details = StringBuilder()

            for (part in parts) {
                val lower = part.lowercase().trim()
                if (lower.contains("d")) {
                    val split = lower.split("d")
                    val num = if (split[0].isEmpty()) 1 else split[0].toIntOrNull() ?: 1
                    val faces = split.getOrNull(1)?.toIntOrNull() ?: 0
                    if (num > 10 || faces > 100000 || faces <= 0) {
                        overflow = true
                        details.append("+OUT_OF_LIMIT")
                    } else {
                        repeat(num) {
                            val r = floor(nextRnd() * faces).roundToLong() + 1L
                            details.append("+d").append(faces).append("(").append(r).append(")")
                            total += r
                        }
                    }
                } else {
                    val constant = lower.toLongOrNull() ?: 0L
                    total += constant
                    details.append("+").append(constant)
                }
            }
            val detailStr = details.toString().removePrefix("+")
            if (overflow) {
                "[dice_result]ROLL:$expr = 超出范围[/dice_result]"
            } else {
                "[dice_result]ROLL:$expr = $detailStr = $total[/dice_result]"
            }
        }
    }

    fun parseAvatarUrl(rawAvatar: String?): String {
        if (rawAvatar.isNullOrBlank()) return ""
        val trimmed = rawAvatar.trim()
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return trimmed.replaceFirst("http://", "https://")
        }
        val httpIdx = trimmed.indexOf("http")
        if (httpIdx >= 0) {
            val rest = trimmed.substring(httpIdx)
            val endIdx = rest.indexOfFirst { it == '"' || it == '\'' || it == '|' || it == '}' || it.isWhitespace() }
            val url = if (endIdx > 0) rest.substring(0, endIdx) else rest
            return url.replace("\\/", "/").replaceFirst("http://", "https://")
        }
        return ""
    }

    fun formatRelativeTime(timestampSeconds: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (timestampSeconds <= 0L) return ""
        val diffSec = (nowMillis / 1000L) - timestampSeconds
        return when {
            diffSec < 60 -> "刚刚"
            diffSec < 3600 -> "${diffSec / 60}分钟前"
            diffSec < 86400 -> "${diffSec / 3600}小时前"
            diffSec < 86400 * 3 -> "${diffSec / 86400}天前"
            else -> {
                val date = Date(timestampSeconds * 1000L)
                val nowYear = SimpleDateFormat("yyyy", Locale.CHINA).format(Date(nowMillis))
                val postYear = SimpleDateFormat("yyyy", Locale.CHINA).format(date)
                val pattern = if (nowYear == postYear) "MM-dd" else "yyyy-M-d"
                SimpleDateFormat(pattern, Locale.CHINA).format(date)
            }
        }
    }

    fun unescapeHtmlEntities(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .replace("<br/>", "\n")
            .replace("<br />", "\n")
            .replace("<br>", "\n")
    }
}
