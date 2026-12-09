package com.zhuang.ngapro.core.ubb

data class EmoticonPack(
    val id: String,
    val title: String,
    val items: List<EmoticonEntry>
)

data class EmoticonEntry(
    val category: String,
    val name: String,
    val assetPath: String
) {
    val ubbCode: String get() = "[s:$category:$name]"
}

object EmoticonRegistry {

    private val acNames = listOf(
        "blink", "goodjob", "上", "中枪",
        "偷笑", "冷", "凌乱", "反对", "吓", "吻", "呆", "咦", "哦", "哭", "哭1",
        "哭笑", "哼", "喘", "喷", "嘲笑", "嘲笑1", "囧", "委屈", "心", "忧伤", "怒",
        "怕", "惊", "愁", "抓狂", "抠鼻", "擦汗", "无语", "晕", "汗", "瞎", "羞",
        "羡慕", "花痴", "茶", "衰", "计划通", "赞同", "闪光", "黑枪"
    )
    private val acFiles = listOf(
        "-47218_5052bca81a77f.png", "-47218_5052bd3b4b3bd.png", "-1324875_50e597f5ce78d.png",
        "-47218_5052bcba15fcf.png", "-47218_5052bcb6e96d1.png", "-47218_5052bd2a0d49a.png",
        "-47218_5052c10aa0303.png", "-47218_5052bcaaacb45.png", "-1324875_50e597c090c58.png",
        "-47218_5052c104b8e27.png", "-47218_5052bc587c6f9.png", "-47218_5052c1076f119.png",
        "-47218_5052bd2497822.png", "-47218_5052bd2fa0790.png", "-47218_5052c0f6da079.png",
        "-47218_5052bc4cc6331.png", "-47218_5052bcf37c4c9.png", "-1324875_513394fbc54e1.gif",
        "-47218_5052bc4f51be7.png", "-47218_5052c1101747c.png", "-47218_5052c10d1f08c.png",
        "-47218_5052bcdd279bc.png", "-47218_5052bce27ab4d.png", "-47218_5052bd35aec58.png",
        "-47218_5052bcdfd9c69.png", "-47218_5052bc835856c.png", "-47218_5052bce4f2963.png",
        "-47218_5052bd330dfad.png", "-47218_5052bc7d91913.png", "-47218_5052c112b3b1b.png",
        "-47218_5052bcf0ba2db.png", "-47218_5052bc8638067.png", "-47218_5052bca55cb6e.png",
        "-47218_5052bc521c04b.png", "-47218_5052bca2a2f43.png", "-47218_5052bcad49530.png",
        "-47218_5052bceb823da.png", "-47218_5052bc80140e3.png", "-47218_5052bcb3b8944.png",
        "-1324875_50d841a63a673.png", "-47218_5052bcf68ddc2.png", "-1324875_50e597e9d6319.png",
        "-47218_5052bd27520ef.png", "-47218_5052bcbe35760.png", "-1324875_50e597f190a11.png"
    )

    private val a2Names = listOf(
        "goodjob", "诶嘿", "偷笑", "怒", "笑",
        "那个…", "哦嗬嗬嗬", "舔", "鬼脸", "冷",
        "大哭", "哭", "恨", "中枪", "囧",
        "你看看你", "doge", "自戳双目", "偷吃", "冷笑",
        "壁咚", "不活了", "不明觉厉", "是在下输了", "你为猴这么",
        "干杯", "干杯2", "异议", "认真", "你已经死了",
        "你这种人…", "妮可妮可妮", "惊", "抢镜头", "yes",
        "有何贵干", "病娇", "lucky", "poi", "囧2",
        "威吓", "jojo立", "jojo立2", "jojo立3", "jojo立4", "jojo立5"
    )
    private val a2Files = listOf(
        "a2_02.png", "a2_05.png", "a2_03.png", "a2_04.png",
        "a2_07.png", "a2_08.png", "a2_09.png", "a2_10.png", "a2_14.png",
        "a2_16.png", "a2_15.png", "a2_17.png", "a2_21.png", "a2_23.png",
        "a2_24.png", "a2_25.png", "a2_27.png", "a2_28.png", "a2_30.png",
        "a2_31.png", "a2_32.png", "a2_33.png", "a2_36.png", "a2_51.png",
        "a2_53.png", "a2_54.png", "a2_55.png", "a2_47.png", "a2_48.png",
        "a2_45.png", "a2_49.png", "a2_18.png", "a2_19.png", "a2_52.png",
        "a2_26.png", "a2_11.png", "a2_12.png", "a2_13.png", "a2_20.png",
        "a2_22.png", "a2_42.png", "a2_37.png", "a2_38.png", "a2_39.png",
        "a2_41.png", "a2_40.png"
    )

    private val pgNames = listOf(
        "战斗力", "哈啤", "满分", "衰", "拒绝",
        "心", "严肃", "吃瓜", "嘣", "嘣2",
        "冻", "谢", "哭", "响指", "转身"
    )
    private val pgFiles = (1..15).map { "pg%02d.png".format(it) }

    private val pstNames = listOf(
        "举手", "亲", "偷笑", "偷笑2", "偷笑3",
        "傻眼", "傻眼2", "兔子", "发光", "呆",
        "呆2", "呆3", "呕", "呵欠", "哭",
        "哭2", "哭3", "嘲笑", "基", "宅",
        "安慰", "幸福", "开心", "开心2", "开心3",
        "怀疑", "怒", "怒2", "怨", "惊吓",
        "惊吓2", "惊呆", "惊呆2", "惊呆3", "惨",
        "斜眼", "晕", "汗", "泪", "泪2",
        "泪3", "泪4", "满足", "满足2", "火星",
        "牙疼", "电击", "看戏", "眼袋", "眼镜",
        "笑而不语", "紧张", "美味", "背", "脸红",
        "脸红2", "腐", "星星眼", "谢", "醉",
        "闷", "闷2", "音乐", "黑脸", "鼻血"
    )
    private val pstFiles = (0..64).map { "pt%02d.png".format(it) }

    private val dtNames = listOf(
        "ROLL", "上", "傲娇", "叉出去", "发光",
        "呵欠", "哭", "啃古头", "嘲笑", "心",
        "怒", "怒2", "怨", "惊", "惊2",
        "无语", "星星眼", "星星眼2", "晕", "注意",
        "注意2", "泪", "泪2", "烧", "笑",
        "笑2", "笑3", "脸红", "药", "衰",
        "鄙视", "闲", "黑脸"
    )
    private val dtFiles = (1..33).map { "dt%02d.png".format(it) }

    val packs: List<EmoticonPack> by lazy {
        listOf(
            EmoticonPack("ac", "AC娘", acNames.zip(acFiles) { n, f -> EmoticonEntry("ac", n, "ac/$f") }),
            EmoticonPack("a2", "AC娘新", a2Names.zip(a2Files) { n, f -> EmoticonEntry("a2", n, "a2/$f") }),
            EmoticonPack("pg", "企鹅", pgNames.zip(pgFiles) { n, f -> EmoticonEntry("pg", n, "pg/$f") }),
            EmoticonPack("pst", "潘斯特", pstNames.zip(pstFiles) { n, f -> EmoticonEntry("pst", n, "pst/$f") }),
            EmoticonPack("dt", "大头", dtNames.zip(dtFiles) { n, f -> EmoticonEntry("dt", n, "dt/$f") })
        )
    }

    private val lookupMap: Map<Pair<String, String>, String> by lazy {
        buildMap {
            packs.forEach { pack ->
                pack.items.forEach { item ->
                    put(item.category to item.name, item.assetPath)
                }
            }
        }
    }

    fun resolveAssetPath(category: String, name: String): String? = lookupMap[category to name]
}
