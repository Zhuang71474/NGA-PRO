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

    @Test
    fun parsesLiteXmlFallbackAndClientDevices() {
        val xml = """
            <?xml version="1.0" encoding="GBK"?>
            <root>
              <__T>
                <tid>778899</tid>
                <fid>516</fid>
                <subject>XML兜底测试贴</subject>
                <authorid>2001</authorid>
                <author>老玩家</author>
              </__T>
              <__ROWS>2</__ROWS>
              <__R__ROWS>2</__R__ROWS>
              <__R__ROWS_PAGE>20</__R__ROWS_PAGE>
              <__U>
                <item>
                  <uid>2001</uid>
                  <username>老玩家</username>
                  <memberid>39</memberid>
                  <rvrc>20</rvrc>
                  <postnum>500</postnum>
                  <regdate>1577808000</regdate>
                  <money>25000</money>
                </item>
                <item>
                  <uid>2002</uid>
                  <username>果粉</username>
                  <memberid>39</memberid>
                  <rvrc>10</rvrc>
                  <postnum>88</postnum>
                </item>
                <__GROUPS><item><item>学徒</item></item></__GROUPS>
              </__U>
              <__R>
                <item>
                  <pid>0</pid>
                  <tid>778899</tid>
                  <fid>516</fid>
                  <lou>0</lou>
                  <authorid>2001</authorid>
                  <content><![CDATA[包含"引号"和\反斜杠也不会报错]]></content>
                  <from_client>8 vivo V2408A</from_client>
                  <postdate>2026-12-09 15:00</postdate>
                </item>
                <item>
                  <pid>10002</pid>
                  <tid>778899</tid>
                  <fid>516</fid>
                  <lou>1</lou>
                  <authorid>2002</authorid>
                  <content>来自苹果设备</content>
                  <from_client>7 iPhone 16 Pro</from_client>
                  <postdate>2026-12-09 15:05</postdate>
                </item>
              </__R>
            </root>
        """.trimIndent()

        val result = api.parseThreadDetailXml(xml, 1)
        assertEquals(2, result.floors.size)
        assertEquals("Android · vivo V2408A", result.floors[0].clientDeviceLabel)
        assertEquals("android", result.floors[0].fromClientModel)
        assertTrue(result.floors[0].content.contains("引号"))
        assertEquals("iPhone 16 Pro", result.floors[1].clientDeviceLabel)
        assertEquals("ios", result.floors[1].fromClientModel)
    }

    @Test
    fun parsesVoteDeltaAndSanitizesDanglingLtInXml() {
        val voteUp = api.parseVoteResult("""{"data":{"0":"操作成功","1":1}}""", like = true)
        assertEquals("操作成功", voteUp.message)
        assertEquals(1, voteUp.delta)

        val voteCancel = api.parseVoteResult("""{"data":{"0":"操作成功","1":-1}}""", like = true)
        assertEquals(-1, voteCancel.delta)

        val dirtyXml = """<root><__T><tid>1</tid><fid>2</fid><subject>1 < 2 & test</subject></__T><__ROWS>1</__ROWS><__R__ROWS>1</__R__ROWS><__R__ROWS_PAGE>20</__R__ROWS_PAGE><__U></__U><__R><item><pid>10</pid><tid>1</tid><fid>2</fid><lou>0</lou><authorid>1</authorid><score>-7</score><score_2>19</score_2><content>股价 < 100 & 跌了<br/>第二行</content></item></__R></root>"""
        val parsed = api.parseThreadDetailXml(dirtyXml, 1)
        assertEquals(1, parsed.floors.size)
        assertEquals(-7, parsed.floors[0].score)
        assertEquals(19, parsed.floors[0].score2)
        assertTrue(parsed.floors[0].content.contains("< 100"))
        assertTrue(parsed.floors[0].content.contains("第二行"))
    }

    @Test
    fun fixesRawNewlinesInsideJsonStringsThatCauseFastJsonUnclosedStr() {
        val rawWithLiteralNewline = "{\"data\":{\"__T\":{\"tid\":99,\"fid\":-7,\"subject\":\"换行\n标题\",\"authorid\":1,\"author\":\"测试\"},\"__ROWS\":1,\"__R__ROWS\":1,\"__R__ROWS_PAGE\":20,\"__U\":{\"1\":{\"username\":\"测试\",\"signature\":\"第一行\r\n第二行\t带制表\"}},\"__R\":{\"0\":{\"pid\":101,\"tid\":99,\"fid\":-7,\"lou\":0,\"authorid\":1,\"content\":\"正文第一行\n正文第二行\",\"postdate\":\"刚刚\"}}}}"
        val parsed = api.parseThreadDetail(rawWithLiteralNewline, 1)
        assertEquals(1, parsed.floors.size)
        assertTrue(parsed.floors[0].content.contains("正文第二行"))
        assertTrue(parsed.floors[0].signature.contains("第二行"))
    }
}
