package com.zhuang.ngapro.core.ubb

sealed interface UbbBlock {
    data class RichParagraph(val inlines: List<UbbInline>) : UbbBlock
    data class Quote(val children: List<UbbBlock>) : UbbBlock
    data class Collapse(val title: String, val children: List<UbbBlock>) : UbbBlock
    data class Code(val language: String, val code: String) : UbbBlock
    data class Image(val url: String, val thumbUrl: String) : UbbBlock
    data class DiceResult(val text: String) : UbbBlock
    data class LesserNuke(val text: String) : UbbBlock
}

sealed interface UbbInline {
    data class Text(
        val text: String,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val underline: Boolean = false,
        val strike: Boolean = false,
        val color: String? = null,
        val sizePercent: Int? = null
    ) : UbbInline

    data class Emoticon(val category: String, val name: String, val assetPath: String) : UbbInline
    data class Link(val label: String, val url: String) : UbbInline
    data class ReplyRef(val pid: Int, val label: String) : UbbInline
    data class TopicRef(val tid: Int, val label: String) : UbbInline
}
