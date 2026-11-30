package com.tianji.app.engine

import kotlinx.serialization.Serializable
import java.time.LocalDate

/**
 * 紫微斗数排盘引擎 —— 安星诀移植自 iztro（MIT）+ Renhuai123/ziwei-doushu 修正层（MIT）。
 * 口径：
 * - 年以正月初一换（农历年口径，与主流排盘软件一致）；
 * - 亮度用《紫微斗数全书》校勘表（ziwei-doushu QS 版）；
 * - 天魁天钺用默认派 KY1（辛年魁午钺寅，主流排盘既定口径）；
 * - 闰月归属 split：初一到十五归本月、十六起归下月（主流默认）；
 * - 四化永远固定（本命四化 = 出生年干四化，倪师口径不做飞星派自化）。
 * 出处见各表旁注释；上游仓库在 docs/reference/_upstream/（仅本地参考）。
 */
object ZiweiEngine {

    private val GAN = "甲乙丙丁戊己庚辛壬癸".toCharArray()
    private val ZHI = "子丑寅卯辰巳午未申酉戌亥".toCharArray()

    /** 十二宫名：自命宫起逆时针布（命宫 s，兄弟 s-1，…… 父母 s-11）。 */
    private val PALACE_NAMES = listOf(
        "命宫", "兄弟", "夫妻", "子女", "财帛", "疾厄",
        "迁移", "交友", "官禄", "田宅", "福德", "父母",
    )

    /** 四化表（年干 → [化禄, 化权, 化科, 化忌]，与 ziwei-doushu constants.ts 同源）。 */
    private val SI_HUA_STARS: List<List<String>> = listOf(
        listOf("廉贞", "破军", "武曲", "太阳"),   // 甲
        listOf("天机", "天梁", "紫微", "太阴"),   // 乙
        listOf("天同", "天机", "文昌", "廉贞"),   // 丙
        listOf("太阴", "天同", "天机", "巨门"),   // 丁
        listOf("贪狼", "太阴", "右弼", "天机"),   // 戊
        listOf("武曲", "贪狼", "天梁", "文曲"),   // 己
        listOf("太阳", "武曲", "太阴", "天同"),   // 庚
        listOf("巨门", "太阳", "文曲", "文昌"),   // 辛
        listOf("天梁", "紫微", "左辅", "武曲"),   // 壬
        listOf("破军", "巨门", "太阴", "贪狼"),   // 癸
    )
    private val SI_HUA_NAMES = listOf("禄", "权", "科", "忌")

    /** 天魁天钺（年干 → 魁支 / 钺支，默认派 KY1）。 */
    private val KUI_YUE: List<Pair<Char, Char>> = listOf(
        '丑' to '未', // 甲
        '子' to '申', // 乙
        '亥' to '酉', // 丙
        '亥' to '酉', // 丁
        '丑' to '未', // 戊
        '子' to '申', // 己
        '丑' to '未', // 庚
        '午' to '寅', // 辛（KY1：主流排盘既定排法）
        '卯' to '巳', // 壬
        '卯' to '巳', // 癸
    )

    /** 禄存（年干 → 支）。 */
    private val LUCUN = "寅卯巳午巳午申酉亥子"

    /** 天马（年支三合 → 四马地，只会落在寅申巳亥）。 */
    private fun tianmaOf(yearBranch: Char): Char = when (yearBranch) {
        '寅', '午', '戌' -> '申'
        '申', '子', '辰' -> '寅'
        '巳', '酉', '丑' -> '亥'
        else -> '巳' // 亥卯未
    }

    /** 命主星（按命宫地支查表，子起）。 */
    private val MING_ZHU = listOf("贪狼", "巨门", "禄存", "文曲", "廉贞", "武曲", "破军", "武曲", "廉贞", "文曲", "禄存", "巨门")

    /** 身主星（按生年地支查表，子起）。 */
    private val SHEN_ZHU = listOf("火星", "天相", "天梁", "天同", "文昌", "天机", "火星", "天相", "天梁", "天同", "文昌", "天机")

    /**
     * 亮度表（《紫微斗数全书》校勘版，数组自寅起；ziwei-doushu QS/DEFAULT 同源）。
     * 表内无明文的星亮度留白（同上游口径）。
     */
    private val BRIGHTNESS: Map<String, List<String>> = mapOf(
        "紫微" to listOf("庙", "旺", "得", "旺", "庙", "庙", "旺", "旺", "得", "旺", "平", "庙"),
        "天机" to listOf("得", "旺", "庙", "平", "庙", "陷", "得", "旺", "庙", "平", "庙", "陷"),
        "太阳" to listOf("旺", "庙", "旺", "旺", "庙", "得", "得", "陷", "不", "陷", "陷", "不"),
        "武曲" to listOf("得", "利", "庙", "平", "旺", "庙", "得", "利", "庙", "平", "旺", "庙"),
        "天同" to listOf("旺", "平", "平", "庙", "不", "不", "旺", "平", "平", "庙", "旺", "不"),
        "廉贞" to listOf("庙", "平", "利", "陷", "平", "利", "庙", "平", "利", "陷", "平", "利"),
        "天府" to listOf("庙", "得", "旺", "得", "旺", "庙", "得", "旺", "旺", "得", "庙", "庙"),
        "太阴" to listOf("陷", "陷", "陷", "陷", "陷", "不", "利", "旺", "旺", "庙", "庙", "庙"),
        "贪狼" to listOf("不", "平", "得", "平", "平", "庙", "不", "平", "得", "利", "平", "庙"),
        "巨门" to listOf("庙", "庙", "陷", "旺", "旺", "不", "庙", "庙", "陷", "旺", "旺", "不"),
        "天相" to listOf("庙", "平", "得", "得", "庙", "得", "庙", "平", "得", "得", "庙", "庙"),
        "天梁" to listOf("庙", "得", "庙", "陷", "庙", "旺", "陷", "得", "得", "陷", "庙", "旺"),
        "七杀" to listOf("庙", "旺", "庙", "平", "旺", "庙", "庙", "旺", "庙", "平", "旺", "庙"),
        "破军" to listOf("得", "陷", "旺", "平", "庙", "旺", "得", "陷", "旺", "平", "庙", "旺"),
        "文曲" to listOf("平", "旺", "庙", "庙", "陷", "旺", "得", "庙", "陷", "旺", "庙", "庙"),
        "铃星" to listOf("庙", "利", "得", "得", "庙", "得", "得", "得", "庙", "陷", "陷", "陷"),
        "擎羊" to listOf("", "陷", "庙", "", "陷", "庙", "", "旺", "庙", "", "旺", "庙"),
    )

    private val MAJORS = setOf("紫微", "天机", "太阳", "武曲", "天同", "廉贞", "天府", "太阴", "贪狼", "巨门", "天相", "天梁", "七杀", "破军")
    private val LUCKY = setOf("文昌", "文曲", "左辅", "右弼", "天魁", "天钺", "禄存", "天马", "红鸾", "天喜")
    private val SHA = setOf("擎羊", "陀罗", "火星", "铃星", "地空", "地劫")

    /**
     * 主星人话释义（一句话，大众可懂）。知识参照 ziwei-doushu STAR_DESCRIPTIONS 的关键词
     * （MIT），文案为本应用自己的白话重写（只学结构不搬原文）。
     */
    val STAR_GLOSS: Map<String, String> = mapOf(
        "紫微" to "帝王星：像团队里的定盘星，天生爱主事、要面子，也扛责任",
        "天机" to "智囊星：脑子快、点子多、善盘算，毛病是想得比做得多",
        "太阳" to "付出型明星：热心爱操心、藏不住话，像太阳一样发光也耗电",
        "武曲" to "财星兼行动派：果断能干、说干就干，就是性子硬、少弯绕",
        "天同" to "福气星：随和好相处，图的是舒心自在，不爱跟人争",
        "廉贞" to "才艺之星：感情丰富、有原则也讲品味，容易又投入又较劲",
        "天府" to "库房星：稳当会攒、心里有账本，求稳永远排在求快前面",
        "太阴" to "温柔月亮：细腻念旧、照顾人，财运走细水长流那一路",
        "贪狼" to "兴趣之星：爱好广、人缘旺、学什么都快，最怕贪多嚼不烂",
        "巨门" to "靠嘴吃饭的星：能辩善疑、分析力强，是非也容易从口出",
        "天相" to "宰相星：靠谱的辅佐型选手，讲条理、替人扛事",
        "天梁" to "长辈星：爱讲道理、爱照顾人，天生带荫护和医药缘",
        "七杀" to "先锋将军：人生大开大合，适合专业深耕，不适合墨守成规",
        "破军" to "先破后立之星：敢打破重来，人生的坎常是翻身的起点",
    )

    /** 十二宫人话释义（宫名 → 它回答人生哪个问题）。 */
    val PALACE_GLOSS: Map<String, String> = mapOf(
        "命宫" to "你自己——性格与人生总开关",
        "兄弟" to "同辈缘分与合作",
        "夫妻" to "感情与婚姻的样子",
        "子女" to "子女缘、桃花后劲与创作",
        "财帛" to "钱的来去方式",
        "疾厄" to "身体底子与情绪",
        "迁移" to "外出发展与远方机遇",
        "交友" to "朋友与人脉的质量",
        "官禄" to "事业舞台与成就方式",
        "田宅" to "家宅、不动产与安定感",
        "福德" to "内心的幸福感和精神生活",
        "父母" to "长辈缘与靠山",
    )

    /** 五行局人话：局数决定大运起步早晚与节奏。 */
    fun juPlain(ju: Int): String = when (ju) {
        2 -> "水二局：起运最早，人生主题换挡也快"
        3 -> "木三局：起运较早，像树一样逐年成材"
        4 -> "金四局：四岁起运，节奏干脆利落"
        5 -> "土五局：起运稍晚，厚积薄发的路子"
        else -> "火六局：起运最晚，后劲足的慢热型"
    }

    /** 命宫人话一句话：主星释义 + 空宫处理。 */
    fun mingPlain(c: ZiweiChart): String {
        val ming = c.palaceByName("命宫")!!
        val majors = ming.stars.filter { it.type == "major" }
        return if (majors.isEmpty()) {
            val borrowed = ming.borrowedStars.joinToString("、")
            if (borrowed.isEmpty()) "命宫无主星，看对面官禄宫的星来定性格底色"
            else "命宫无主星，性格底色借对宫的${borrowed}来看——外在随和，内里带着那颗星的脾气"
        } else {
            majors.joinToString("；") { "${it.name}：${STAR_GLOSS[it.name] ?: ""}" }
        }
    }

    private fun starType(name: String): String = when (name) {
        in MAJORS -> "major"
        in LUCKY -> "lucky"
        in SHA -> "sha"
        else -> "minor"
    }

    private fun brightnessOf(name: String, baseIdx: Int): String? {
        val row = BRIGHTNESS[name] ?: return null
        return row.getOrNull(baseIdx)?.ifEmpty { null }
    }

    private fun mod12(i: Int): Int = ((i % 12) + 12) % 12
    private fun mod10(i: Int): Int = ((i % 10) + 10) % 10

    /** 五虎遁：年干索引 → 寅宫天干索引（甲己丙、乙庚戊、丙辛庚、丁壬壬、戊癸甲）。 */
    private fun tigerStem(yearStemIdx: Int): Int = when (yearStemIdx % 5) {
        0 -> 2
        1 -> 4
        2 -> 6
        3 -> 8
        else -> 0
    }

    /** 五行局：命宫干支纳音 → 局数（2-6）。公式与 iztro getFiveElementsClass 同源。 */
    fun juOf(soulStemIdx: Int, soulBranchIdx: Int): Int {
        val stemPair = soulStemIdx / 2 + 1
        val branchPair = mod12(soulBranchIdx) % 6 / 2 + 1
        var idx = stemPair + branchPair
        while (idx > 5) idx -= 5
        // idx 1..5 → 木三 / 金四 / 水二 / 火六 / 土五
        return when (idx) {
            1 -> 3
            2 -> 4
            3 -> 2
            4 -> 6
            else -> 5
        }
    }

    fun juName(ju: Int): String =
        mapOf(2 to "水二局", 3 to "木三局", 4 to "金四局", 5 to "土五局", 6 to "火六局")[ju] ?: ""

    // ------------------------------------------------------------------
    // 农历（正月初一换年口径，复用 BaziEngine 农历引擎；闰月 split 归属）
    // ------------------------------------------------------------------

    private data class EffLunar(val year: Int, val month: Int, val day: Int)

    private fun effectiveLunar(date: LocalDate): EffLunar {
        val ld = BaziEngine.solarToLunar(date.year, date.monthValue, date.dayOfMonth)
        if (!ld.leap) return EffLunar(ld.year, ld.month, ld.day)
        // 闰月 split：初一到十五归本月，十六起归下月
        return if (ld.day <= 15) {
            EffLunar(ld.year, ld.month, ld.day)
        } else {
            var m = ld.month + 1
            var y = ld.year
            if (m > 12) {
                m = 1
                y += 1
            }
            EffLunar(y, m, ld.day)
        }
    }

    // ------------------------------------------------------------------
    // 数据模型
    // ------------------------------------------------------------------

    @Serializable
    data class ZiweiStar(
        val name: String,
        val type: String,          // major / lucky / sha / minor
        val brightness: String? = null,
        val siHua: String? = null,
    )

    @Serializable
    data class ZiweiPalace(
        val baseIdx: Int,          // 寅基索引 0-11（寅=0）
        val stemIdx: Int,          // 宫干索引 0-9
        val name: String,
        val stars: List<ZiweiStar>,
        val daXianStart: Int,      // 大限起始虚岁
        val isShenGong: Boolean,
        val isEmpty: Boolean,      // 无主星
        val borrowedStars: List<String>, // 空宫借自对宫的主星
    ) {
        val ganzhi: String get() = "${GAN[stemIdx]}${ZHI[branchIdx]}"
        val branch: String get() = ZHI[branchIdx].toString()
        val branchIdx: Int get() = mod12(baseIdx + 2) // 寅基0 → 地支寅(2)
    }

    @Serializable
    data class ZiweiChart(
        val solarText: String,
        val lunarText: String,
        val shichen: String,
        val sex: String,
        val yinYangGender: String,   // 阳男/阴男/阳女/阴女
        val yearGanzhi: String,      // 农历年干支（正月初一换年）
        val mingGongBaseIdx: Int,
        val shenGongBaseIdx: Int,
        val ju: Int,
        val palaces: List<ZiweiPalace>, // 12 宫，按寅基索引 0-11 排
        val currentDaxian: ZiweiPalace?,
        val mingZhu: String,
        val shenZhu: String,
        val warnings: List<String> = emptyList(),
    ) {
        val juText: String get() = juName(ju)
        fun palaceByName(name: String): ZiweiPalace? = palaces.firstOrNull { it.name == name }
    }

    // ------------------------------------------------------------------
    // 排盘
    // ------------------------------------------------------------------

    /**
     * 核心排盘。时辰必填（紫微无时辰不成盘）。
     * longitude 给定时按时辰中点做真太阳时校正（与八字同公式）：可能跨时辰（全盘随变）、可能跨日。
     */
    fun compute(solarDate: LocalDate, shichenIn: String, sex: String, longitude: Double? = null): ZiweiChart {
        require(shichenIn in listOf("子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥")) {
            "紫微斗数需要时辰，请先补全"
        }
        val warnings = ArrayList<String>()
        var t = ZHI.indexOf(shichenIn[0]) // 时支索引（已校验为单字时辰名）
        var effSolar = solarDate
        if (longitude != null) {
            // 时辰中点（子=00:00 起，每辰两小时），与八字 SHICHEN_MID 同口径
            val midHour = t * 2
            val (corrMin, dayOffset) = BaziEngine.trueSolarCorrection(
                solarDate.year, solarDate.monthValue, solarDate.dayOfMonth, midHour, 0, longitude,
            )
            if (dayOffset != 0) {
                effSolar = solarDate.plusDays(dayOffset.toLong())
                warnings.add("真太阳时校正跨日，排盘日已调整为 $effSolar")
            }
            val norm = ((midHour * 60 + corrMin) % 1440.0 + 1440.0) % 1440.0
            val correctedBranch = if (norm >= 1380 || norm < 60) 0 else ((norm - 60) / 120).toInt() + 1
            val rounded = Math.round(corrMin).toInt()
            warnings.add(
                "真太阳时校正${if (rounded > 0) "+" else ""}$rounded 分钟（按${shichenIn}时中点，经度 $longitude）",
            )
            if (correctedBranch != t) {
                warnings.add("校正后时辰由 $shichenIn 变为 ${ZHI[correctedBranch]}，全盘按 ${ZHI[correctedBranch]} 时重排")
                t = correctedBranch
            }
        }
        val shichen = ZHI[t].toString()
        val lunar = effectiveLunar(effSolar)
        val monthIdx = lunar.month - 1            // 寅基：正月=0
        val yearStemIdx = mod10(lunar.year - 4)   // 年干：甲0…癸9
        val yearBranchIdx = mod12(lunar.year - 4) // 年支：子0…亥11

        // 命宫：寅起顺数生月、逆数生时；身宫：顺数生时（iztro getSoulAndBody 同源）
        val soulBase = mod12(monthIdx - t)
        val bodyBase = mod12(monthIdx + t)

        val tiger = tigerStem(yearStemIdx)
        // 五行局按命宫干支纳音：地支口径（子起），非寅基
        val ju = juOf(mod10(tiger + soulBase), mod12(soulBase + 2))

        // 紫微定位（起紫微诀：局数除日数商前走；无余起虎口；小于局守宫中——iztro getStartIndex 同源）
        var offset = 0
        var quotient: Int
        do {
            val divisor = lunar.day + offset
            quotient = divisor / ju
            if (divisor % ju == 0) break
            offset++
        } while (true)
        var ziweiBase = mod12(mod12(quotient) - 1)
        ziweiBase = if (offset % 2 == 0) mod12(ziweiBase + offset) else mod12(ziweiBase - offset)
        val tianfuBase = mod12(12 - ziweiBase)

        // 星曜网格：寅基索引 → (星名) 列表
        val grid = Array(12) { mutableListOf<String>() }
        fun put(name: String, baseIdx: Int) {
            grid[mod12(baseIdx)].add(name)
        }

        // 14 主星（紫微逆去天机星，隔一太阳武曲辰；天府顺行有太阴，七杀空三是破军）
        listOf("紫微", "天机", "", "太阳", "武曲", "天同", "", "", "廉贞").forEachIndexed { i, name ->
            if (name.isNotEmpty()) put(name, ziweiBase - i)
        }
        listOf("天府", "太阴", "贪狼", "巨门", "天相", "天梁", "七杀", "", "", "", "破军").forEachIndexed { i, name ->
            if (name.isNotEmpty()) put(name, tianfuBase + i)
        }

        // 时系：文昌（戌起逆时）、文曲（辰起顺时）、地空（亥起逆）、地劫（亥起顺）
        put("文昌", 8 - t)
        put("文曲", 2 + t)
        put("地空", 9 - t)
        put("地劫", 9 + t)

        // 月系：左辅（辰起顺月）、右弼（戌起逆月）、天刑（酉起顺月）、天姚（丑起顺月）
        put("左辅", 2 + (lunar.month - 1))
        put("右弼", 8 - (lunar.month - 1))
        put("天刑", 9 + (lunar.month - 1))
        put("天姚", 1 + (lunar.month - 1))

        // 年系：禄存擎羊陀罗（禄前羊刃、禄后陀罗）、魁钺（KY1）、天马、火铃、红鸾天喜
        // 地支 → 寅基统一 -2（寅支=2 → 寅基0）
        val lucun = ZHI.indexOf(LUCUN[yearStemIdx])
        put("禄存", lucun - 2)
        put("擎羊", lucun - 2 + 1)
        put("陀罗", lucun - 2 - 1)
        put("天魁", ZHI.indexOf(KUI_YUE[yearStemIdx].first) - 2)
        put("天钺", ZHI.indexOf(KUI_YUE[yearStemIdx].second) - 2)
        put("天马", ZHI.indexOf(tianmaOf(ZHI[yearBranchIdx])) - 2)
        // 火铃（年支组起子时顺数时辰；寅基口径）
        val (huoStart, lingStart) = when (ZHI[yearBranchIdx]) {
            '寅', '午', '戌' -> 11 to 1   // 丑 / 卯
            '申', '子', '辰' -> 0 to 8    // 寅 / 戌
            '巳', '酉', '丑' -> 1 to 8    // 卯 / 戌
            else -> 7 to 8                // 酉 / 戌（亥卯未）
        }
        put("火星", huoStart + t)
        put("铃星", lingStart + t)
        val hongluan = mod12(1 - yearBranchIdx)  // 卯(寅基1)起子年逆数年支
        put("红鸾", hongluan)
        put("天喜", hongluan + 6)

        // 本命四化（年干，永远固定）
        val sihuaMap = HashMap<String, String>()
        SI_HUA_STARS[yearStemIdx].forEachIndexed { i, starName -> sihuaMap[starName] = SI_HUA_NAMES[i] }

        // 十二宫：命宫 soulBase，宫名逆布，宫干自寅顺布
        val palaces = (0..11).map { base ->
            val palaceOffset = mod12(soulBase - base) // 0=命宫 1=兄弟 … 11=父母
            val stars = grid[base]
                .map { n -> ZiweiStar(n, starType(n), brightnessOf(n, base), sihuaMap[n]) }
                .sortedBy { it.type }
            val majors = stars.filter { it.type == "major" }
            val borrowed = if (majors.isEmpty()) {
                grid[mod12(base + 6)].filter { it in MAJORS }
            } else emptyList()
            ZiweiPalace(
                baseIdx = base,
                stemIdx = mod10(tiger + base),
                name = PALACE_NAMES[palaceOffset],
                stars = stars,
                daXianStart = ju,
                isShenGong = base == bodyBase,
                isEmpty = majors.isEmpty(),
                borrowedStars = borrowed,
            )
        }

        // 大限：起限年龄=局数；阳男阴女顺行、阴男阳女逆行（农历年干阴阳）
        val yangYear = yearStemIdx % 2 == 0
        val forward = if (sex == "男") yangYear else !yangYear
        val palacesWithDaxian = palaces.map { p ->
            val i = if (forward) mod12(p.baseIdx - soulBase) else mod12(soulBase - p.baseIdx)
            p.copy(daXianStart = ju + 10 * i)
        }

        val yinYangGender = "${if (yangYear) "阳" else "阴"}$sex"
        val currentAge = LocalDate.now().year - solarDate.year + 1 // 虚岁（简化按公历年差+1）
        val currentDaxian = palacesWithDaxian
            .filter { currentAge >= it.daXianStart && currentAge < it.daXianStart + 10 }
            .minByOrNull { it.daXianStart }

        val lunarFull = BaziEngine.solarToLunar(effSolar.year, effSolar.monthValue, effSolar.dayOfMonth)

        return ZiweiChart(
            solarText = effSolar.toString(),
            lunarText = BaziEngine.formatLunar(lunarFull),
            shichen = shichen,
            sex = sex,
            yinYangGender = yinYangGender,
            yearGanzhi = "${GAN[yearStemIdx]}${ZHI[yearBranchIdx]}",
            mingGongBaseIdx = soulBase,
            shenGongBaseIdx = bodyBase,
            ju = ju,
            palaces = palacesWithDaxian,
            currentDaxian = currentDaxian,
            mingZhu = MING_ZHU[mod12(soulBase + 2)],   // 按命宫地支（子起）
            shenZhu = SHEN_ZHU[yearBranchIdx],
            warnings = warnings.toList(),
        )
    }

    // ------------------------------------------------------------------
    // 报告（给 LLM 的排盘事实）
    // ------------------------------------------------------------------

    fun formatReport(c: ZiweiChart): String {
        val lines = ArrayList<String>()
        lines.add("## 输入")
        lines.add("- 阳历：${c.solarText} · 农历：${c.lunarText} · ${c.shichen}时 · ${c.sex}")
        lines.add("- 年干支（正月初一换年口径）：${c.yearGanzhi} · ${c.yinYangGender}")
        lines.add("- 命宫：${c.palaceByName("命宫")?.ganzhi} · 身宫：${c.palaces.firstOrNull { it.isShenGong }?.ganzhi}")
        lines.add("- 五行局：${c.juText} · 命主星：${c.mingZhu} · 身主星：${c.shenZhu}")
        lines.add("")
        lines.add("## 十二宫")
        lines.add("| 宫 | 干支 | 主星（亮度·四化） | 吉煞杂曜 | 大限（虚岁） |")
        lines.add("|---|---|---|---|---|")
        for (p in c.palaces) {
            val majors = p.stars.filter { it.type == "major" }
                .joinToString("、") {
                    it.name + (it.brightness?.let { b -> "($b)" } ?: "") + (it.siHua?.let { h -> "化$h" } ?: "")
                }
            val minors = p.stars.filter { it.type != "major" }
                .joinToString("、") { it.name + (it.siHua?.let { h -> "化$h" } ?: "") }
            val borrow = if (p.isEmpty && p.borrowedStars.isNotEmpty()) "（空宫，借${p.borrowedStars.joinToString("、")}）" else ""
            lines.add(
                "| ${p.name}${if (p.isShenGong) "·身宫" else ""} | ${p.ganzhi} " +
                    "| ${majors.ifEmpty { "空宫$borrow" }} | ${minors.ifEmpty { "—" }} | ${p.daXianStart}-${p.daXianStart + 9} |",
            )
        }
        lines.add("")
        val cur = c.currentDaxian
        if (cur != null) {
            lines.add("## 当前大限")
            lines.add("- 现走 ${cur.name} 大限（虚岁 ${cur.daXianStart}-${cur.daXianStart + 9}，${cur.ganzhi}宫）")
            lines.add("")
        }
        lines.add("## 警告")
        if (c.warnings.isEmpty()) lines.add("- 无") else c.warnings.forEach { lines.add("- $it") }
        lines.add("")
        return lines.joinToString("\n")
    }
}
