package com.zhuang.ngapro.core.network

import com.alibaba.fastjson.JSONObject
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Parses NGA's compact XML endpoint (`read.php?...&lite=xml`) into the same FastJson JSONObject
 * shape as `__output=8`. Used as a rock-solid fallback whenever NGA's PHP JSON serializer emits
 * malformed `unclosed str` JSON (e.g. GBK backslash quote-eating or unescaped control chars).
 */
object NgaReaderXmlParser {

    private val ILLEGAL_XML_CHARS = Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F]")
    private val LEAF_TEXT_TAGS = setOf("content", "subject", "signature", "sign", "honor", "username", "author", "alterinfo")
    // Escapes stray bare `<` inside text nodes while preserving valid XML tags / CDATA / comments
    private val BARE_LT_REGEX = Regex("<(?![/?!A-Za-z_])")
    private val BARE_AMP_REGEX = Regex("&(?!(?:amp|lt|gt|quot|apos|#\\d+|#x[0-9a-fA-F]+);)")

    fun parseToRootObject(rawXml: String): JSONObject {
        val cleaned = ILLEGAL_XML_CHARS.replace(rawXml.trimStart { it.isWhitespace() || it == '\uFEFF' }, "")
        val xmlStart = cleaned.indexOf('<')
        if (xmlStart < 0) throw IllegalStateException("XML 响应无效")
        val trimmed = if (xmlStart > 0) cleaned.substring(xmlStart) else cleaned
        val sanitized = BARE_AMP_REGEX.replace(BARE_LT_REGEX.replace(trimmed, "&lt;"), "&amp;")

        return runCatching { parseXmlStrict(sanitized) }.getOrElse { firstErr ->
            // Rescue truncated XML streams (e.g. NGA server cutting off mid-<content> -> END_DOCUMENT)
            val repaired = repairTruncatedXml(sanitized)
            runCatching { parseXmlStrict(repaired) }.getOrElse { throw firstErr }
        }
    }

    private fun parseXmlStrict(xmlBody: String): JSONObject {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            isExpandEntityReferences = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }
        val doc = factory.newDocumentBuilder().parse(InputSource(StringReader(xmlBody)))
        val rootEl = doc.documentElement ?: throw IllegalStateException("XML 缺少根节点")
        val dataObj = elementToValue(rootEl) as? JSONObject ?: JSONObject()
        return JSONObject().apply { put("data", dataObj) }
    }

    /**
     * Closes unclosed XML tags when NGA's PHP server truncates the response mid-floor
     * (e.g. `expected: END_TAG {}content (position: END_DOCUMENT)`), preserving every floor received so far.
     */
    fun repairTruncatedXml(xml: String): String {
        // Strip incomplete trailing tag fragment like `<con` or `</it`
        val lastLt = xml.lastIndexOf('<')
        val lastGt = xml.lastIndexOf('>')
        var safe = if (lastLt > lastGt) xml.substring(0, lastLt) else xml
        // Close unclosed CDATA if truncated inside <![CDATA[...
        val lastCdataOpen = safe.lastIndexOf("<![CDATA[")
        val lastCdataClose = safe.lastIndexOf("]]>")
        if (lastCdataOpen > lastCdataClose) {
            safe += "]]>"
        }
        val stack = ArrayDeque<String>()
        val tagRegex = Regex("<(/?)([A-Za-z_][A-Za-z0-9_:-]*)(?:\\s[^>]*)?(/?)>")
        for (m in tagRegex.findAll(safe)) {
            val isClosing = m.groupValues[1] == "/"
            val name = m.groupValues[2]
            val isSelfClosing = m.groupValues[3] == "/"
            if (isSelfClosing) continue
            if (isClosing) {
                while (stack.isNotEmpty()) {
                    val top = stack.removeLast()
                    if (top == name) break
                }
            } else {
                stack.addLast(name)
            }
        }
        if (stack.isEmpty()) return safe
        val sb = StringBuilder(safe)
        while (stack.isNotEmpty()) {
            sb.append("</").append(stack.removeLast()).append('>')
        }
        return sb.toString()
    }

    private fun elementToValue(element: Element): Any {
        val tagName = element.tagName
        // Text fields like <content> may accidentally contain inline <br/>; always extract full text cleanly
        if (tagName in LEAF_TEXT_TAGS) {
            return collectLeafText(element)
        }
        val childElements = mutableListOf<Element>()
        val children = element.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType == Node.ELEMENT_NODE) {
                childElements.add(node as Element)
            }
        }
        if (childElements.isEmpty()) {
            return element.textContent.orEmpty()
        }

        val obj = JSONObject()
        var itemIdx = 0
        for (child in childElements) {
            val tag = child.tagName
            val value = elementToValue(child)
            val key = when {
                tag != "item" -> tag
                tagName == "__U" && value is JSONObject -> {
                    val uid = value.getString("uid").orEmpty()
                    if (uid.isNotBlank()) uid else (itemIdx++).toString()
                }
                else -> (itemIdx++).toString()
            }
            obj[key] = value
        }
        return obj
    }

    private fun collectLeafText(element: Element): String {
        val sb = StringBuilder()
        val children = element.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            when (node.nodeType) {
                Node.TEXT_NODE, Node.CDATA_SECTION_NODE -> sb.append(node.nodeValue.orEmpty())
                Node.ELEMENT_NODE -> {
                    val child = node as Element
                    if (child.tagName.equals("br", ignoreCase = true)) {
                        sb.append("<br/>")
                    } else {
                        sb.append(collectLeafText(child))
                    }
                }
            }
        }
        return sb.toString()
    }
}
