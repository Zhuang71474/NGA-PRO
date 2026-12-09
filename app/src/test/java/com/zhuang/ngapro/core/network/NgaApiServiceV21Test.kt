package com.zhuang.ngapro.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NgaApiServiceV21Test {

    private val api = NgaApiService(NgaHttpClient({ "" }, { "https://bbs.nga.cn" }))

    @Test
    fun parsesRichFloorAccountInfoAndHotReplies() {
        val sample = """
            window.script_muti_get_var_store={
              "data":{
                "__T":{"tid":456789,"fid":-7,"subject":"测试主贴","authorid":1001,"author":"测试楼主"},
                "__ROWS":2,
                "__R__ROWS":2,
                "__R__ROWS_PAGE":20,
                "__U":{
                  "1001":{
                    "username":"测试楼主",
                    "memberid":39,
                    "rvrc":15,
                    "postnum":888,
                    "regdate":1577808000,
                    "money":123456,
                    "ipLoc":"江苏省",
                    "honor":" 1799999999 资深水友",
                    "medal":"10,20",
                    "signature":"我的签名"
                  },
                  "1002":{
                    "username":"神评大佬",
                    "memberid":39,
                    "rvrc":100,
                    "postnum":12000,
                    "regdate":1500000000,
                    "money":500,
                    "ip_loc":"上海市"
                  },
                  "__GROUPS":{"39":{"0":"学徒"}},
                  "__MEDALS":{"10":{"1":"艾泽拉斯老兵"},"20":{"1":"热心坛友"}}
                },
                "__R":{
                  "0":{"pid":0,"tid":456789,"fid":-7,"lou":0,"authorid":1001,"content":"主楼正文","postdate":"2026-12-09 12:00","17":"99002"},
                  "1":{"pid":99002,"tid":456789,"fid":-7,"lou":1,"authorid":1002,"content":"这是一条高赞神评","score":88,"postdate":"2026-12-09 12:05"}
                }
              }
            }
        """.trimIndent()

        val result = api.parseThreadDetail(sample, 1)
        assertEquals(2, result.floors.size)
        val op = result.floors[0]
        assertEquals("江苏省", op.ipLocation)
        assertEquals("12金34银56铜", op.moneyText)
        assertEquals("资深水友", op.honor)
        assertEquals(listOf("艾泽拉斯老兵", "热心坛友"), op.medals)
        assertTrue(op.regDate.matches(Regex("\\d{4}-\\d{2}-\\d{2}")))

        assertEquals(1, result.hotFloors.size)
        assertEquals(99002, result.hotFloors[0].pid)
        assertEquals("上海市", result.hotFloors[0].ipLocation)
    }

    @Test
    fun parsesOfficialCategoriesAndCloudFavorites() {
        val catJson = """
            {"data":{"0":{"name":"网事杂谈","groups":{"0":{"name":"大漩涡","forums":{"0":{"fid":-7,"name":"网事杂谈","info":"水区"}}}}}}}
        """.trimIndent()
        val cats = api.parseOfficialCategories(catJson)
        assertEquals(1, cats.size)
        assertEquals("网事杂谈", cats[0].name)
        assertEquals(-7, cats[0].sub[0].content[0].fid)

        val favJson = """
            {"data":{"0":[{"fid":516,"name":"王者荣耀"},{"fid":321,"stid":0,"name":"DOTA2"}]}}
        """.trimIndent()
        val favs = api.parseCloudFavoriteBoards(favJson)
        assertEquals(2, favs.size)
        assertEquals(516, favs[0].fid)
        assertEquals("DOTA2", favs[1].name)
    }
}
