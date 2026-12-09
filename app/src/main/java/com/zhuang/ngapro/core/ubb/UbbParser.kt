package com.zhuang.ngapro.core.ubb

import com.zhuang.ngapro.core.network.NgaJsonCleaner

object UbbParser {

    private const val NGA_ATTACH_HOST = "https://img.nga.178.com/attachments"

    private val BLOCK_PATTERN = Regex(
        "(\\[quote](.*?)\\[/quote])|" +
            "(\\[collapse(?:=(.*?))?](.*?)\\[/collapse])|" +
            "(\\[code(?:=(.*?))?](.*?)\\[/code])|" +
            "(\\[img]\\s*(.*?)\\s*\\[/img])|" +
            "(\\[dice_result](.*?)\\[/dice_result])|" +
            "(\\[lessernuke](.*?)\\[/lessernuke])",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val INLINE_TOKEN_PATTERN = Regex(
        "(\\[s:([^:\\]]+):([^\\]]+)])|" +
            "(\\[url(?:=([^\\]]+))?](.*?)\\[/url])|" +
            "(\\[pid=([^\\]]+)](.*?)\\[/pid])|" +
            "(\\[tid=([^\\]]+)](.*?)\\[/tid])|" +
            "(\\[uid=[^\\]]*](.*?)\\[/uid])|" +
            "(\\[b](.*?)\\[/b])|" +
            "(\\[i](.*?)\\[/i])|" +
            "(\\[u](.*?)\\[/u])|" +
            "(\\[del](.*?)\\[/del])|" +
            "(\\[color=([^\\]]+)](.*?)\\[/color])|" +
            "(\\[size=(\\d+)%?](.*?)\\[/size])",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    fun parse(rawContent: String, ngaHost: String = "https://bbs.nga.cn"): List<UbbBlock> {
        if (rawContent.isBlank()) return emptyList()
        val normalized = NgaJsonCleaner.unescapeHtmlEntities(rawContent)
            .replace(Regex("\\[align=[^\\]]*]|\\[/align]|\\[l]|\\[/l]|\\[r]|\\[/r]|\\[list]|\\[/list]|\\[table]|\\[/table]|\\[tr]|\\[/tr]|\\[td[^\\]]*]|\\[/td]|\\[font=[^\\]]*]|\\[/font]|\\[h]|\\[/h]|\\[item]|\\[/item]", RegexOption.IGNORE_CASE), "")
            .replace("[*]", "\n• ")
        return parseBlocks(normalized, ngaHost, depth = 0)
    }

    fun extractImageUrls(blocks: List<UbbBlock>): List<String> {
        val urls = mutableListOf<String>()
        fun walk(list: List<UbbBlock>) {
            list.forEach { block ->
                when (block) {
                    is UbbBlock.Image -> urls.add(block.url)
                    is UbbBlock.Quote -> walk(block.children)
                    is UbbBlock.Collapse -> walk(block.children)
                    else -> Unit
                }
            }
        }
        walk(blocks)
        return urls
    }

    private fun parseBlocks(input: String, ngaHost: String, depth: Int): List<UbbBlock> {
        if (input.isBlank()) return emptyList()
        if (depth > 4) {
            return listOf(UbbBlock.RichParagraph(parseInlines(input, ngaHost)))
        }
        val blocks = mutableListOf<UbbBlock>()
        var cursor = 0

        for (m in BLOCK_PATTERN.findAll(input)) {
            if (m.range.first > cursor) {
                val before = input.substring(cursor, m.range.first).trim('\n', '\r')
                if (before.isNotBlank()) {
                    blocks.add(UbbBlock.RichParagraph(parseInlines(before, ngaHost)))
                }
            }

            when {
                m.groups[1] != null -> {
                    val inner = m.groupValues[2].trim()
                    blocks.add(UbbBlock.Quote(parseBlocks(inner, ngaHost, depth + 1)))
                }
                m.groups[3] != null -> {
                    val title = m.groupValues[4].trim().ifBlank { "点击展开折叠内容" }
                    val inner = m.groupValues[5].trim()
                    blocks.add(UbbBlock.Collapse(title, parseBlocks(inner, ngaHost, depth + 1)))
                }
                m.groups[6] != null -> {
                    val lang = m.groupValues[7].trim()
                    val code = m.groupValues[8].trim('\n', '\r')
                    blocks.add(UbbBlock.Code(lang, code))
                }
                m.groups[9] != null -> {
                    val rawImg = m.groupValues[10].trim()
                    val fullUrl = normalizeImageUrl(rawImg)
                    if (fullUrl.isNotBlank()) {
                        blocks.add(UbbBlock.Image(url = fullUrl, thumbUrl = fullUrl))
                    }
                }
                m.groups[11] != null -> {
                    blocks.add(UbbBlock.DiceResult(m.groupValues[12].trim()))
                }
                m.groups[13] != null -> {
                    blocks.add(UbbBlock.LesserNuke(m.groupValues[14].trim()))
                }
            }
            cursor = m.range.last + 1
        }

        if (cursor < input.length) {
            val tail = input.substring(cursor).trim('\n', '\r')
            if (tail.isNotBlank()) {
                blocks.add(UbbBlock.RichParagraph(parseInlines(tail, ngaHost)))
            }
        }
        return blocks
    }

    private fun parseInlines(
        input: String,
        ngaHost: String,
        bold: Boolean = false,
        italic: Boolean = false,
        underline: Boolean = false,
        strike: Boolean = false,
        color: String? = null,
        sizePercent: Int? = null
    ): List<UbbInline> {
        val result = mutableListOf<UbbInline>()
        var cursor = 0

        for (m in INLINE_TOKEN_PATTERN.findAll(input)) {
            if (m.range.first > cursor) {
                val plain = input.substring(cursor, m.range.first)
                if (plain.isNotEmpty()) {
                    result.add(UbbInline.Text(plain, bold, italic, underline, strike, color, sizePercent))
                }
            }
            when {
                // Emoticon [s:ac:偷笑]
                m.groups[1] != null -> {
                    val cat = m.groupValues[2].trim()
                    val name = m.groupValues[3].trim()
                    val assetPath = EmoticonRegistry.resolveAssetPath(cat, name)
                    if (assetPath != null) {
                        result.add(UbbInline.Emoticon(cat, name, assetPath))
                    } else {
                        result.add(UbbInline.Text("[$name]", bold, italic, underline, strike, color, sizePercent))
                    }
                }
                // [url]
                m.groups[4] != null -> {
                    val hrefRaw = m.groupValues[5].ifBlank { m.groupValues[6] }.trim()
                    val label = m.groupValues[6].trim().ifBlank { hrefRaw }
                    val url = if (hrefRaw.startsWith("/")) "${ngaHost.trimEnd('/')}$hrefRaw" else hrefRaw
                    result.add(UbbInline.Link(label, url))
                }
                // [pid=...]
                m.groups[7] != null -> {
                    val pidParam = m.groupValues[8].substringBefore(",").trim().toIntOrNull() ?: 0
                    val label = m.groupValues[9].trim().ifBlank { "回复" }
                    result.add(UbbInline.ReplyRef(pidParam, "[$label]"))
                }
                // [tid=...]
                m.groups[10] != null -> {
                    val tidParam = m.groupValues[11].substringBefore(",").trim().toIntOrNull() ?: 0
                    val label = m.groupValues[12].trim().ifBlank { "主题 $tidParam" }
                    result.add(UbbInline.TopicRef(tidParam, "[$label]"))
                }
                // [uid=...]
                m.groups[13] != null -> {
                    result.add(UbbInline.Text(m.groupValues[14], bold = true, italic, underline, strike, color ?: "#C7933E", sizePercent))
                }
                // [b]
                m.groups[15] != null -> {
                    result.addAll(parseInlines(m.groupValues[16], ngaHost, true, italic, underline, strike, color, sizePercent))
                }
                // [i]
                m.groups[17] != null -> {
                    result.addAll(parseInlines(m.groupValues[18], ngaHost, bold, true, underline, strike, color, sizePercent))
                }
                // [u]
                m.groups[19] != null -> {
                    result.addAll(parseInlines(m.groupValues[20], ngaHost, bold, italic, true, strike, color, sizePercent))
                }
                // [del]
                m.groups[21] != null -> {
                    result.addAll(parseInlines(m.groupValues[22], ngaHost, bold, italic, underline, true, color, sizePercent))
                }
                // [color=...]
                m.groups[23] != null -> {
                    result.addAll(parseInlines(m.groupValues[25], ngaHost, bold, italic, underline, strike, m.groupValues[24].trim(), sizePercent))
                }
                // [size=...]
                m.groups[26] != null -> {
                    val pct = m.groupValues[27].toIntOrNull()
                    result.addAll(parseInlines(m.groupValues[28], ngaHost, bold, italic, underline, strike, color, pct))
                }
            }
            cursor = m.range.last + 1
        }

        if (cursor < input.length) {
            val tail = input.substring(cursor)
            if (tail.isNotEmpty()) {
                result.add(UbbInline.Text(tail, bold, italic, underline, strike, color, sizePercent))
            }
        }
        return result
    }

    private fun normalizeImageUrl(raw: String): String {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return ""
        val url = when {
            cleaned.startsWith("./") -> "$NGA_ATTACH_HOST${cleaned.removePrefix(".")}"
            cleaned.startsWith("/") -> "$NGA_ATTACH_HOST$cleaned"
            cleaned.startsWith("http://") -> cleaned.replaceFirst("http://", "https://")
            cleaned.startsWith("https://") -> cleaned
            else -> "$NGA_ATTACH_HOST/$cleaned"
        }
        return url.replace(Regex("\\.(png|jpg|jpeg|gif)\\.(thumb_s|medium|thumb|thumb_ss)\\.jpg$", RegexOption.IGNORE_CASE), ".$1")
    }
}
