package com.zhuang.ngapro

import com.zhuang.ngapro.core.ubb.UbbBlock
import com.zhuang.ngapro.core.ubb.UbbInline
import com.zhuang.ngapro.core.ubb.UbbParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UbbParserTest {

    @Test
    fun parsesBlocksAndEmoticons() {
        val input = """
            [quote]这是引用内容[/quote]
            正文[b]加粗[/b][s:ac:偷笑]
            [collapse=剧透警告]隐藏内容[/collapse]
            [img]./mon_202601/01/test.png.medium.jpg[/img]
        """.trimIndent()

        val blocks = UbbParser.parse(input)
        assertTrue(blocks.any { it is UbbBlock.Quote })
        assertTrue(blocks.any { it is UbbBlock.Collapse && it.title == "剧透警告" })

        val img = blocks.filterIsInstance<UbbBlock.Image>().firstOrNull()
        assertEquals("https://img.nga.178.com/attachments/mon_202601/01/test.png", img?.url)

        val para = blocks.filterIsInstance<UbbBlock.RichParagraph>().first()
        assertTrue(para.inlines.any { it is UbbInline.Emoticon && it.category == "ac" && it.name == "偷笑" })
        assertTrue(para.inlines.any { it is UbbInline.Text && it.bold && it.text == "加粗" })
    }
}
