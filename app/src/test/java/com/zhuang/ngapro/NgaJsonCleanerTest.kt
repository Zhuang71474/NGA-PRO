package com.zhuang.ngapro

import com.zhuang.ngapro.core.network.NgaApiService
import com.zhuang.ngapro.core.network.NgaHttpClient
import com.zhuang.ngapro.core.network.NgaJsonCleaner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NgaJsonCleanerTest {

    @Test
    fun cleansNonStandardNgaJson() {
        val dirty = """window.script_muti_get_var_store={"data":{"subject":+123,"content":007}/*${'$'}js${'$'}*/};"""
        val cleaned = NgaJsonCleaner.cleanRawJson(dirty)
        assertTrue(cleaned.contains("\"subject\":\"+123\""))
        assertTrue(cleaned.contains("\"content\":\"007\""))
        assertFalse(cleaned.contains("script_muti_get_var_store"))
        assertFalse(cleaned.endsWith(";"))
    }

    @Test
    fun decodesAnonymousAuthorName() {
        val decoded = NgaJsonCleaner.decodeAnonymousName("#anony_1234567890abcdef1234567890abcdef")
        assertEquals(6, decoded.length)
        assertFalse(decoded.startsWith("#anony_"))
    }

    @Test
    fun resolvesDiceDeterministically() {
        val first = NgaJsonCleaner.resolveDiceRolls("Roll: [dice]1d100[/dice]", authorId = 12345, tid = 20000000, pid = 300000000)
        val second = NgaJsonCleaner.resolveDiceRolls("Roll: [dice]1d100[/dice]", authorId = 12345, tid = 20000000, pid = 300000000)
        assertEquals(first, second)
        assertTrue(first.contains("[dice_result]ROLL:1d100 ="))
    }

    @Test
    fun parsesEscapedAvatarUrl() {
        val raw = """{"0":"http:\/\/img.nga.178.com\/avatars\/2024\/a.png","l":1}"""
        val parsed = NgaJsonCleaner.parseAvatarUrl(raw)
        assertEquals("https://img.nga.178.com/avatars/2024/a.png", parsed)
    }

    @Test
    fun parsesDirtyThreadDetailWithFastJsonWithoutCorruptingColons() {
        val fakeRaw = """window.script_muti_get_var_store={"data":{"__T":{"tid":456789,"fid":516,"subject":"王者荣耀测试","authorid":1001,"author":"测试楼主"},"__ROWS":2,"__R__ROWS":2,"__R__ROWS_PAGE":20,"__U":{"1001":{"username":"测试楼主","rvrc":10,"postnum":88}},"__R":{0:{"pid":9001,"tid":456789,"fid":516,"lou":0,"authorid":1001,"content":"打了30分钟, 12:30才结束，让更多nt来恶心你[s:ac:呆]<br/>还有金蝉\t测试","postdate":"2026-12-09"},1:"corrupted_floor_entry",}},"time":1700000000};"""
        val api = NgaApiService(NgaHttpClient({ "" }, { "https://bbs.nga.cn" }))
        val detail = api.parseThreadDetail(fakeRaw, 1)
        assertEquals(456789, detail.tid)
        assertEquals(1, detail.floors.size)
        assertTrue(detail.floors[0].content.contains("12:30"))
        assertTrue(detail.floors[0].content.contains("[s:ac:呆]"))
    }
}
