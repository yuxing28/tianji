package com.tianji.app.engine

import java.time.LocalDate

/**
 * 今日黄历（轻量版）——纯规则推导，无外部数据集。
 * 口径与 docs/reference/fengshui/scripts_kanyu_almanac.py 的 day_flags 一致：
 * 建除十二神（月支日为建）、日冲煞方、大忌（月破/正四废，《协纪辨方书》）、
 * 俗忌（岁破日/受死，通书用法）。完整宜忌清单依赖通书数据集，本引擎不含；
 * 「宜忌」以建除传统含义作提示，仅供娱乐参考。
 */
object AlmanacEngine {

    private const val GAN = "甲乙丙丁戊己庚辛壬癸"
    private const val ZHI = "子丑寅卯辰巳午未申酉戌亥"

    // 建除十二神：月支之日为建，依次顺布（节气月交界处与 lunar_python 逐日口径或有 ±1 日差异）
    private val JIANCHU = listOf("建", "除", "满", "平", "定", "执", "破", "危", "成", "收", "开", "闭")

    // 建除传统含义一句话（通书常用口径，作黄历提示）
    private val JIANCHU_NOTE = mapOf(
        "建" to "宜出行上任会友，忌动土",
        "除" to "宜清扫除旧，忌开市",
        "满" to "宜祈福开市，忌服药",
        "平" to "宜修整平和之事",
        "定" to "宜签约订盟，静中可行",
        "执" to "宜立约持事，忌搬迁",
        "破" to "月破之日，诸事不宜",
        "危" to "宜谨慎守常，忌冒险",
        "成" to "宜开业成礼，诸事可成",
        "收" to "宜收纳纳财，忌开市",
        "开" to "宜开业开工，见贵求名",
        "闭" to "宜静养收束，忌开市出行",
    )

    // 月支 → 受死日支（通书俗忌，同上游 SHOUSI 表）
    private val SHOUSI = mapOf(
        "寅" to "戌", "卯" to "辰", "辰" to "亥", "巳" to "巳", "午" to "子", "未" to "午",
        "申" to "丑", "酉" to "未", "戌" to "寅", "亥" to "申", "子" to "卯", "丑" to "酉",
    )

    // 正四废：以节气月所在季论（春庚申辛酉 / 夏壬子癸亥 / 秋甲寅乙卯 / 冬丙午丁巳）
    private val SIFEI = mapOf(
        "寅" to setOf("庚申", "辛酉"), "卯" to setOf("庚申", "辛酉"), "辰" to setOf("庚申", "辛酉"),
        "巳" to setOf("壬子", "癸亥"), "午" to setOf("壬子", "癸亥"), "未" to setOf("壬子", "癸亥"),
        "申" to setOf("甲寅", "乙卯"), "酉" to setOf("甲寅", "乙卯"), "戌" to setOf("甲寅", "乙卯"),
        "亥" to setOf("丙午", "丁巳"), "子" to setOf("丙午", "丁巳"), "丑" to setOf("丙午", "丁巳"),
    )

    // 日支三合组 → 煞方（与 FengshuiEngine 年家三煞同一张表，用于日冲煞方）
    private val DAY_SHA: Map<String, String> = buildMap {
        for ((g, dir) in listOf(
            "申子辰" to "南", "寅午戌" to "北", "巳酉丑" to "东", "亥卯未" to "西",
        )) for (b in g) put(b.toString(), dir)
    }

    fun chongZhi(zhi: String): String = ZHI[(ZHI.indexOf(zhi) + 6) % 12].toString()

    data class DayInfo(
        val date: LocalDate,
        val lunarText: String,
        val yearGz: String,
        val dayGz: String,
        val jianchu: String,
        val jianchuNote: String,
        val chong: String,     // 「冲马(午)」形式
        val sha: String,       // 「煞南」形式
        val flags: List<String>,   // 大忌：月破 / 正四废
        val suji: List<String>,    // 俗忌：岁破日 / 受死
    )

    fun dayInfo(date: LocalDate): DayInfo {
        val dayIdx = BaziEngine.dayGzIndex(date.year, date.monthValue, date.dayOfMonth)
        val (dayGan, dayZhi) = BaziEngine.gzFromIndex(dayIdx)
        val dayGz = "$dayGan$dayZhi"
        val yearGz = BaziEngine.liunianGz(date.year)
        val yearZhi = yearGz.last().toString()
        val monthZhi = BaziEngine.monthZhiAt(date)

        val jcIdx = (ZHI.indexOf(dayZhi) - ZHI.indexOf(monthZhi) + 12) % 12
        val jianchu = JIANCHU[jcIdx]

        val chong = chongZhi(dayZhi)
        val chongShengxiao = "鼠牛虎兔龙蛇马羊猴鸡狗猪"[ZHI.indexOf(chong)]

        val flags = ArrayList<String>(2)
        if (jianchu == "破") flags.add("月破")
        if (dayGz in (SIFEI[monthZhi] ?: emptySet())) flags.add("正四废")

        val suji = ArrayList<String>(2)
        if (dayZhi == chongZhi(yearZhi)) suji.add("岁破日")
        if (SHOUSI[monthZhi] == dayZhi) suji.add("受死")

        val lunarText = BaziEngine.formatLunar(BaziEngine.solarToLunar(date.year, date.monthValue, date.dayOfMonth))
        return DayInfo(
            date = date,
            lunarText = lunarText,
            yearGz = yearGz,
            dayGz = dayGz,
            jianchu = jianchu,
            jianchuNote = JIANCHU_NOTE[jianchu] ?: "",
            chong = "冲$chongShengxiao($chong)",
            sha = "煞${DAY_SHA[dayZhi] ?: "—"}",
            flags = flags,
            suji = suji,
        )
    }

    /** 报告（给 LLM 的当日黄历事实）。 */
    fun report(i: DayInfo): String {
        val lines = ArrayList<String>()
        lines.add("## 当日黄历（本地引擎计算）")
        lines.add("- 公历：${i.date}")
        lines.add("- 农历：${i.lunarText}")
        lines.add("- 年柱：${i.yearGz} · 日柱：${i.dayGz}")
        lines.add("- 建除十二神：${i.jianchu}（${i.jianchuNote}）")
        lines.add("- 日冲煞：${i.chong} · ${i.sha}")
        if (i.flags.isNotEmpty()) lines.add("- 大忌（传统口径）：${i.flags.joinToString("、")}——当日不宜办大事")
        if (i.suji.isNotEmpty()) lines.add("- 俗忌（通书口径）：${i.suji.joinToString("、")}——提示即可，不必吓人")
        if (i.flags.isEmpty() && i.suji.isEmpty()) lines.add("- 无月破、正四废、岁破、受死等忌")
        lines.add("")
        lines.add("## 解读风格要求")
        lines.add("- 每日一言：两三句话，可引建除含义与当下季节，语气平和，给一个今天就能做的小建议")
        lines.add("- 有忌的日期只作提醒，不下断语、不吓人，最后仍按系统要求收尾")
        return lines.joinToString("\n")
    }
}
