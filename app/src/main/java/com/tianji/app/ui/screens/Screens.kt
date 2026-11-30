package com.tianji.app.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tianji.app.data.AppSettingsStore
import com.tianji.app.data.HistoryState
import com.tianji.app.data.HistoryStore
import com.tianji.app.data.InputMemoryStore
import com.tianji.app.data.LlmConfig
import com.tianji.app.data.LlmConfigStore
import com.tianji.app.data.LocalCleanupOptions
import com.tianji.app.data.LocalDataManager
import com.tianji.app.data.LLM_PRESETS
import com.tianji.app.data.ResultPayload
import com.tianji.app.engine.AlmanacEngine
import com.tianji.app.engine.BaziEngine
import com.tianji.app.engine.FengshuiEngine
import com.tianji.app.engine.MarriageEngine
import com.tianji.app.engine.TarotEngine
import com.tianji.app.engine.ZiweiEngine
import com.tianji.app.llm.LlmClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collect
import java.text.SimpleDateFormat
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

// ---------------------------------------------------------------------------
// 输入辅助
// ---------------------------------------------------------------------------

private val SHICHEN_OPTIONS = listOf("未知", "子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥")

private fun shichenOrNull(s: String): String? = if (s == "未知") null else s

internal fun parseLongitudeOrNull(raw: String): Double? {
    val text = raw.trim()
    if (text.isEmpty()) return null
    val value = text.toDoubleOrNull()
        ?: throw IllegalArgumentException("经度格式不正确，请输入数字")
    if (!value.isFinite() || value !in -180.0..180.0) {
        throw IllegalArgumentException("经度应在 -180 到 180 之间")
    }
    return value
}

internal fun parseCompassDegreesOrNull(raw: String): Double? {
    val text = raw.trim()
    if (text.isEmpty()) return null
    val value = text.toDoubleOrNull()
        ?: throw IllegalArgumentException("罗盘度数格式不正确，请输入数字")
    if (!value.isFinite() || value !in 0.0..360.0) {
        throw IllegalArgumentException("罗盘度数应在 0 到 360 之间")
    }
    return value % 360.0
}

internal fun parseMoveInYearOrNull(raw: String): Int? {
    val text = raw.trim()
    if (text.isEmpty()) return null
    val value = text.toIntOrNull()
        ?: throw IllegalArgumentException("入住年份格式不正确，请输入四位年份")
    if (value !in 1864..2100) {
        throw IllegalArgumentException("入住年份应在 1864 到 2100 之间")
    }
    return value
}

private val SHICHEN_TIME = mapOf(
    "子" to "23-01", "丑" to "01-03", "寅" to "03-05", "卯" to "05-07",
    "辰" to "07-09", "巳" to "09-11", "午" to "11-13", "未" to "13-15",
    "申" to "15-17", "酉" to "17-19", "戌" to "19-21", "亥" to "21-23",
)

/** 时辰选项：带公钟点提示，大众不用记子丑寅卯对应几点。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShichenChips(label: String, selected: String, onSelect: (String) -> Unit) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(4.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SHICHEN_OPTIONS.forEach { o ->
            val text = if (o == "未知") "未知" else "${o}时 ${SHICHEN_TIME[o]}"
            FilterChip(selected = selected == o, onClick = { onSelect(o) }, label = { Text(text) })
        }
    }
}

private const val BAZI_HINT =
    "本次解读基于本地八字排盘引擎输出的事实（四柱、十神、大运、流年、神煞、五行分布、原局关系）。" +
        "请按以下固定顺序分析，逐条展开、每步都引用盘面证据：\n" +
        "1. 日主强弱：先论得令（月支是否当令/生扶）、再论得地（坐下与地支通根，藏干加权）、后论得势（天干透出比劫印星多寡），三步都给结论。\n" +
        "2. 十神六亲：逐柱读十神组合与生克路径，落到性格、事业、财官、六亲。\n" +
        "3. 神煞逐条全覆盖：报告列出的每颗神煞都要点到并解释含义，不得跳过。\n" +
        "4. 五行平衡与调候：结合五行分布两口径，引用《穷通宝鉴》日主逐月调候用神（说明喜忌）。\n" +
        "5. 格局取用：按《子平真诠》以月令为主取格（月令透干者优先），旺极/衰极不成格时按《神峰通考》病药说论病与药。\n" +
        "6. 大运：逐运简评喜忌；大运天干管前五年是传统一家之言，须注明。\n" +
        "7. 流年：只谈当年趋势与注意事项，不下断语。\n" +
        "8. 宫位论：年柱祖上/早年、月柱父母兄弟、日柱自己与配偶、时柱子女晚年（依《千里命稿》），结合宫位星情交叉验证。\n" +
        "9. 历史校准与建议：把前述结论收束成 2-4 条可执行建议。\n" +
        "行文要求：明确提到所引典籍名（如「按《穷通宝鉴》…」）；排版用短段落，多用「-」列表；结尾输出「大白话总结」一段。"

private const val MARRIAGE_HINT =
    "本次解读基于本地合婚引擎的六维评分（天干合冲/地支关系/冲害刑/日柱互动/五行互补/纳音）。" +
        "重点：解释每项得分的依据，再给相处建议；分数是参考不是审判。"

private const val STICK_HINT =
    "本次解读基于本地求签引擎给出的签文。先用一句话点出签意，再结合求签人的问题给生活化建议。"

private const val TAROT_HINT =
    "本次解读基于本地塔罗引擎的抽牌结果（牌阵位置与正逆位）。请按以下纪律解读：\n" +
        "1. 逐张解读：单张先看元素与数字含义——权杖=火/行动激情、圣杯=水/情感关系、宝剑=风/思维冲突、星币=土/物质身体；数字牌旅程 Ace(种子)→2(权衡)→3(初步成形)→4(停驻)→5(冲突失落)→6(恢复馈赠)→7(评估坚持)→8(精进加速)→9(近完成)→10(完成交棒)；宫廷牌=人物状态：侍从(学习)→骑士(行动)→皇后(滋养)→国王(掌控)。\n" +
        "2. 逆位不用恐怖化，按五读法选最贴切一种：能量阻塞 / 过度内化 / 延迟 / 反转（由外转内或由内转外）/ 强度调低。\n" +
        "3. 整体结构：花色密度（3张以上主导→该元素是课题主线；某花色缺席→该领域本局缺位）；大阿卡纳比例（过半=灵魂议题、1-2张=日常事件点缀、无大卡=琐碎事务期）。\n" +
        "4. 牌与牌的关系（只输出结论，不逐条罗列推演过程）：愚人之旅相邻位、同数字牌共振、对位牌（如魔术师/女祭司、战车/力量、死神/审判）、同宫廷角色冲突、元素互作（火风相生、水土相生、火水相克、风土相克）。\n" +
        "5. 叙事弧串牌：起点(现状)→张力(阻力)→转折(关键牌)→出口(本周可执行的一个具体动作)→回响(一张收尾提示)。\n" +
        "6. 语言规则：禁止巴纳姆式放之四海皆准的话（例：「你在纠结」「需要平衡」单独成句），每个判断必须挂到具体牌或位置上；结尾给一句把主动权交还给问卜者的话（牌指方向，走不走由你）。\n" +
        "塔罗是自我梳理的工具，不是预言。"

private const val FENGSHUI_HINT =
    "本次解读基于本地风水引擎输出（命卦八宅、元运、玄空飞星盘、宅命配合、流年煞方）。" +
        "解读顺序：先玄空飞星——山星管人丁健康、向星管财禄，结合各宫旺衰与格局判断坐向利弊；再八宅——命卦四吉方如何利用、四凶方如何避开；" +
        "最后结合流年煞方（太岁/岁破/三煞/五黄/二黑）给当年注意事项，这些方位宜静不宜动。" +
        "建议优先级：峦头为先（看得见的形局），移形易位（换卧室/挪床位/换书桌位）优先于摆件化煞，不推销吉祥物。" +
        "提醒：精确坐向以罗盘实测为准，兼向超 3° 时各派主张替卦两盘并参。"

private const val TODAY_HINT =
    "本次解读基于本地黄历引擎的当日事实（日柱、建除十二神、日冲煞方、月破/岁破等忌）。" +
        "给一段简短的每日一言：结合建除含义与当下季节写两三句，语气平和带人味，" +
        "最后落在一个今天就能做到的小建议上；有忌的日子只作提醒，不吓人、不下断语。"

private const val ZIWEI_HINT =
    "本次解读基于本地紫微斗数引擎输出（十二宫干支、主星亮度、生年四化、大限、空宫借星；正月初一换年口径）。" +
        "解读顺序：1) 命宫主星与身宫定性（性格底色）；2) 官禄宫与财帛宫（事业与财运倾向）；" +
        "3) 夫妻宫（感情模式）；4) 现走大限（十年主题）。纪律：术语第一次出现用一句话解释；" +
        "空宫要说明是借对宫主星来看；亮度只谈庙旺与陷的差别，不逐颗罗列；" +
        "四化只点出禄忌落宫的影响，不下断语；结尾给 2-3 条可执行建议。"

// ---------------------------------------------------------------------------
// 今日
// ---------------------------------------------------------------------------

private val QUOTES = listOf(
    "凡所有相，皆是虚妄。",
    "知命者不怨天，知己者不怨人。",
    "吉人自有天相，心安即是归处。",
    "祸福无门，惟人自召。",
    "命由己造，福自己求。",
    "但行好事，莫问前程。",
    "水到渠成，花开有时。",
    "知足者常乐，能忍者自安。",
    "山重水复疑无路，柳暗花明又一村。",
    "沉舟侧畔千帆过，病树前头万木春。",
    "随风潜入夜，润物细无声。",
    "长风破浪会有时，直挂云帆济沧海。",
    "不畏浮云遮望眼，自缘身在最高层。",
    "问渠那得清如许，为有源头活水来。",
    "纸上得来终觉浅，绝知此事要躬行。",
    "江畔何人初见月，江月何年初照人。",
    "心静自然凉，事缓则圆。",
    "运去金成铁，时来铁似金。",
    "春有百花秋有月，夏有凉风冬有雪。",
    "若无闲事挂心头，便是人间好时节。",
)

/** 「每日」类内容按日期确定性选取：同一天稳定，跨天轮换，禁用 random。 */
internal fun dailyPick(list: List<String>, date: LocalDate): String =
    list[Math.floorMod(date.toEpochDay(), list.size.toLong()).toInt()]

private val CHINA_ZONE = ZoneId.of("Asia/Shanghai")

internal fun nextDayRefreshDelayMillis(now: ZonedDateTime): Long {
    val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
    return (Duration.between(now, nextMidnight).toMillis() + 1_000).coerceAtLeast(1_000)
}

@Composable
private fun rememberTodayDate(): LocalDate {
    var today by remember { mutableStateOf(LocalDate.now(CHINA_ZONE)) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = ZonedDateTime.now(CHINA_ZONE)
            delay(nextDayRefreshDelayMillis(now))
            today = LocalDate.now(CHINA_ZONE)
        }
    }
    return today
}

@Composable
fun TodayScreen(
    onSettings: () -> Unit,
    onBazi: () -> Unit,
    onZiwei: () -> Unit,
    onMarriage: () -> Unit,
    onTarot: () -> Unit,
    onFengshui: () -> Unit,
    onHistory: () -> Unit,
) {
    val today = rememberTodayDate()
    val now = remember(today) { today.atStartOfDay(CHINA_ZONE) }
    var almanacRetry by remember { mutableStateOf(0) }
    val almanac = remember(today, almanacRetry) {
        runCatching { AlmanacEngine.dayInfo(today) }.getOrNull()
    }
    val yearGz = remember(today) { BaziEngine.liunianGz(today.year) }
    val quote = remember(today) { dailyPick(QUOTES, today) }
    val context = LocalContext.current
    val history by remember { HistoryStore.flow(context) }.collectAsState(initial = null)
    val recent = (history as? HistoryState.Ready)?.entries.orEmpty()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberTabScroll("today"))
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("TIANJI", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("天机", style = MaterialTheme.typography.headlineMedium)
            }
            IconButton(onClick = onSettings) {
                Icon(Icons.Outlined.Settings, contentDescription = "设置")
            }
        }
        Spacer(Modifier.height(12.dp))
        ChartHub.storageError?.let { message ->
            SectionCard {
                Text("本机存储提醒", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(4.dp))
                Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onSettings) { Text("前往设置") }
            }
            Spacer(Modifier.height(12.dp))
        }
        Reveal(0) {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "今日天时",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${almanac?.date ?: now.toLocalDate()} · ${yearGz}年",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    almanac?.lunarText ?: "${now.monthValue}月${now.dayOfMonth}日",
                    style = MaterialTheme.typography.headlineMedium,
                )
                if (almanac == null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "黄历信息暂时无法计算，日期仍可查看。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    TextButton(
                        onClick = { almanacRetry += 1 },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    ) { Text("重试") }
                }
                almanac?.let { alm ->
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(alm.dayGz, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "建除 · ${alm.jianchu}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                alm.jianchuNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            "冲煞",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(36.dp),
                        )
                        Text("${alm.chong} · ${alm.sha}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (alm.flags.isNotEmpty() || alm.suji.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.Top) {
                            Text(
                                "忌",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(36.dp),
                            )
                            Text(
                                (alm.flags + alm.suji).joinToString("、"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(10.dp))
                Text(
                    "今日一言",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(quote, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("开始探索", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "从生辰信息开始，排盘在本机完成。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Reveal(1) { ModuleCard(Icons.Outlined.GridView, "八字排盘", "四柱 · 大运 · 流年", onBazi) }
        Spacer(Modifier.height(8.dp))
        Reveal(2) { ModuleCard(Icons.Outlined.Star, "紫微斗数", "十二宫 · 大限 · 四化", onZiwei) }
        Spacer(Modifier.height(8.dp))
        Reveal(3) { ModuleCard(Icons.Outlined.FavoriteBorder, "姻缘测算", "合婚 · 求签", onMarriage) }
        Spacer(Modifier.height(20.dp))
        Text("更多测算", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        Reveal(3) { ModuleCard(Icons.Outlined.Style, "塔罗占卜", "单张 · 三张 · 凯尔特十字", onTarot) }
        Spacer(Modifier.height(8.dp))
        Reveal(4) { ModuleCard(Icons.Outlined.Explore, "风水堪舆", "命卦八宅 · 玄空飞星", onFengshui) }
        Spacer(Modifier.height(12.dp))
        almanac?.let { alm ->
            Reveal(4) {
                AiInterpretSection(
                    facts = AlmanacEngine.report(alm),
                    moduleHint = TODAY_HINT,
                    onGoSettings = onSettings,
                    module = "今日",
                    inputSummary = "${alm.date} · ${alm.dayGz}日 · ${alm.jianchu}",
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        // 最近解读（Dashboard「Recent」段）：纯文本单行预览，不渲染富文本（DSH 文本三表示）
        if (history is HistoryState.Corrupt) {
            Spacer(Modifier.height(12.dp))
            SectionCard {
                Text("解读历史读取失败", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(4.dp))
                Text(
                    "本机记录可能已损坏，可前往历史页查看并清理。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onHistory) { Text("查看历史") }
            }
        }
        if (recent.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Reveal(5) {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("最近解读", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            onClick = onHistory,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                        ) { Text("全部", style = MaterialTheme.typography.labelSmall) }
                    }
                    Spacer(Modifier.height(4.dp))
                    recent.take(3).forEachIndexed { index, e ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Column(Modifier.padding(vertical = 6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    e.module,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    historyTime(e.time),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                e.input.ifBlank { "（无输入）" },
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
        Text(
            "本地排盘 · AI 解读 · 仅供娱乐参考",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun MoreScreen(
    onTarot: () -> Unit,
    onFengshui: () -> Unit,
    onHistory: () -> Unit,
    onSettings: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberTabScroll("more"))
            .padding(16.dp),
    ) {
        PageHeader(tag = "MORE · 工具与偏好", title = "更多")
        Text("探索", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        ModuleCard(Icons.Outlined.Style, "塔罗占卜", "单张 · 三张 · 凯尔特十字", onTarot)
        Spacer(Modifier.height(8.dp))
        ModuleCard(Icons.Outlined.Explore, "风水堪舆", "命卦八宅 · 玄空飞星 · 流年煞方", onFengshui)
        Spacer(Modifier.height(20.dp))
        Text("记录与偏好", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        ModuleCard(Icons.Outlined.History, "解读历史", "查看、展开或清空过往解读", onHistory)
        Spacer(Modifier.height(8.dp))
        ModuleCard(Icons.Outlined.Settings, "设置", "模型服务 · 主题 · 隐私", onSettings)
        Spacer(Modifier.height(16.dp))
        Text(
            "排盘在本机完成；只有发起 AI 解读时，才会把排盘所需的最小字段发送到你配置的模型服务。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------------------------------------------------------------------------
// 八字
// ---------------------------------------------------------------------------

@Composable
fun BaziScreen(onGoSettings: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val savedDate by InputMemoryStore.flow(context, "bazi.date").collectAsState(initial = null)
    val savedShichen by InputMemoryStore.flow(context, "bazi.shichen").collectAsState(initial = null)
    val savedSex by InputMemoryStore.flow(context, "bazi.sex").collectAsState(initial = null)
    val savedLongitude by InputMemoryStore.flow(context, "bazi.longitude").collectAsState(initial = null)
    var shichenTouched by rememberSaveable { mutableStateOf<String?>(null) }
    var sexTouched by rememberSaveable { mutableStateOf<String?>(null) }
    var lonTouched by rememberSaveable { mutableStateOf<String?>(null) }
    val shichen = shichenTouched ?: savedShichen ?: "未知"
    val sex = sexTouched ?: savedSex ?: "男"
    val lon = lonTouched ?: savedLongitude ?: ""
    var err by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }
    // 首次使用留空，已保存的生日自动回填。
    val birth = rememberSaveable(saver = BirthInputStateSaver) { BirthInputState(savedDate ?: "") }
    LaunchedEffect(savedDate) {
        if (!birth.touched) birth.solarDate = savedDate.orEmpty()
    }
    val inputKey = listOf(
        birth.fingerprint(), shichen, sex, lon.trim(),
    ).joinToString("|")

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberTabScroll("bazi"))
            .padding(16.dp),
    ) {
        PageHeader(tag = "BAZHI · 生辰四柱", title = "八字排盘")
        Spacer(Modifier.height(12.dp))
        SectionCard {
            BirthInputField("出生信息", birth)
            Spacer(Modifier.height(8.dp))
            ShichenChips("时辰（两小时一辰，不确定可选未知）", shichen) { shichenTouched = it }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("男", "女").forEach {
                    FilterChip(selected = sex == it, onClick = { sexTouched = it }, label = { Text(it) })
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = lon, onValueChange = { lonTouched = it },
                label = { Text("出生地经度（可选，真太阳时校正，如 116.4 北京）") },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    if (submitting) return@Button
                    val requestedKey = inputKey
                    scope.launch {
                        submitting = true
                        err = null
                        try {
                            val d = birth.resolve()
                            val lonVal = parseLongitudeOrNull(lon)
                            val result = withContext(Dispatchers.Default) {
                                BaziEngine.compute(
                                    d,
                                    shichenIn = shichenOrNull(shichen),
                                    sex = sex,
                                    longitude = lonVal,
                                )
                            }
                            InputMemoryStore.save(context, "bazi.date", d.toString())
                            InputMemoryStore.save(context, "bazi.shichen", shichen)
                            InputMemoryStore.save(context, "bazi.sex", sex)
                            InputMemoryStore.save(context, "bazi.longitude", lonVal?.toString().orEmpty())
                            ChartHub.bazi = result
                            ChartHub.baziInput = requestedKey
                            ChartHub.saveSnapshot(context, "bazi", requestedKey, ResultPayload.Bazi(result))
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            err = e.message ?: "计算失败，请重试"
                        } finally {
                            submitting = false
                        }
                    }
                },
                enabled = !submitting,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (submitting) "排盘中…" else "开始排盘") }
            err?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
        }
        val r = ChartHub.bazi
        if (r != null) {
            StaleResultNotice(ChartHub.baziInput != null && ChartHub.baziInput != inputKey)
            Spacer(Modifier.height(12.dp))
            Reveal(0) {
                Column {
                    BaziPaperCard(r)
                    Spacer(Modifier.height(10.dp))
                    PlainNote(
                        "十神 = 四柱里其他干支对你（日主）扮演的角色：正官像管你的领导、" +
                            "正财像你的钱和感情、正印像护你的长辈；下面的大运 = 每十年换一次的天气",
                    )
                    if (r.warnings.isNotEmpty()) {
                        Text(
                            "注意：${r.warnings.joinToString("、")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Reveal(1) {
                SectionCard {
                    Text("大运", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${if (r.forward) "顺排" else "逆排"} · 起运 ${r.qiyunText}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    r.dayunRows.forEach { KV(it.ages, it.gz) }
                    Spacer(Modifier.height(8.dp))
                    PlainNote("每行一个十年段，干支就是在那段岁月里陪你走的天气——帮你还是耗你，AI 解读会逐段讲")
                }
            }
            Spacer(Modifier.height(8.dp))
            Reveal(2) {
                AiInterpretSection(
                    facts = BaziEngine.formatReport(r),
                    moduleHint = BAZI_HINT,
                    onGoSettings = onGoSettings,
                    module = "八字",
                    inputSummary = "${r.solarText.substringBefore(' ')} · ${r.sex} · 时辰${r.shichenText}",
                    followUps = listOf("事业", "财运", "感情婚姻", "健康"),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 紫微
// ---------------------------------------------------------------------------

@Composable
fun ZiweiScreen(onGoSettings: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val savedDate by InputMemoryStore.flow(context, "ziwei.date").collectAsState(initial = null)
    val savedShichen by InputMemoryStore.flow(context, "ziwei.shichen").collectAsState(initial = null)
    val savedSex by InputMemoryStore.flow(context, "ziwei.sex").collectAsState(initial = null)
    val savedLongitude by InputMemoryStore.flow(context, "ziwei.longitude").collectAsState(initial = null)
    var shichenTouched by rememberSaveable { mutableStateOf<String?>(null) }
    var sexTouched by rememberSaveable { mutableStateOf<String?>(null) }
    var lonTouched by rememberSaveable { mutableStateOf<String?>(null) }
    val shichen = shichenTouched ?: savedShichen ?: "未知"
    val sex = sexTouched ?: savedSex ?: "男"
    val lon = lonTouched ?: savedLongitude ?: ""
    var err by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }
    val birth = rememberSaveable(saver = BirthInputStateSaver) { BirthInputState(savedDate ?: "") }
    LaunchedEffect(savedDate) {
        if (!birth.touched) birth.solarDate = savedDate.orEmpty()
    }
    val inputKey = listOf(
        birth.fingerprint(), shichen, sex, lon.trim(),
    ).joinToString("|")

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberTabScroll("ziwei"))
            .padding(16.dp),
    ) {
        PageHeader(tag = "ZIWEI · 十二宫命盘", title = "紫微斗数")
        Spacer(Modifier.height(12.dp))
        SectionCard {
            BirthInputField("出生信息", birth)
            Spacer(Modifier.height(8.dp))
            ShichenChips("时辰（紫微无时辰不成盘，尽量问准）", shichen) { shichenTouched = it }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("男", "女").forEach {
                    FilterChip(selected = sex == it, onClick = { sexTouched = it }, label = { Text(it) })
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = lon, onValueChange = { lonTouched = it },
                label = { Text("出生地经度（可选，真太阳时校正，如 116.4 北京）") },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    if (submitting) return@Button
                    if (shichenOrNull(shichen) == null) {
                        err = "紫微斗数必须有出生时辰。可以先记下大概时间，确认后再来排盘"
                        return@Button
                    }
                    val requestedKey = inputKey
                    scope.launch {
                        submitting = true
                        err = null
                        try {
                            val d = birth.resolve()
                            val lonVal = parseLongitudeOrNull(lon)
                            val result = withContext(Dispatchers.Default) {
                                ZiweiEngine.compute(d, shichen, sex, lonVal)
                            }
                            InputMemoryStore.save(context, "ziwei.date", d.toString())
                            InputMemoryStore.save(context, "ziwei.shichen", shichen)
                            InputMemoryStore.save(context, "ziwei.sex", sex)
                            InputMemoryStore.save(context, "ziwei.longitude", lonVal?.toString().orEmpty())
                            ChartHub.ziwei = result
                            ChartHub.ziweiInput = requestedKey
                            ChartHub.saveSnapshot(context, "ziwei", requestedKey, ResultPayload.Ziwei(result))
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            err = e.message ?: "计算失败，请重试"
                        } finally {
                            submitting = false
                        }
                    }
                },
                enabled = !submitting,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (submitting) "排盘中…" else "开始排盘") }
            err?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
        }
        val c = ChartHub.ziwei
        if (c != null) {
            StaleResultNotice(ChartHub.ziweiInput != null && ChartHub.ziweiInput != inputKey)
            val ming = c.palaceByName("命宫")
            Spacer(Modifier.height(12.dp))
            Reveal(0) {
                SectionCard {
                    Text("命盘总览", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    // 结论金句：命宫主星 + 五行局（引擎确定性推导）
                    ResultHeadline(
                        ming?.stars?.filter { it.type == "major" }?.joinToString("、") { it.name }
                            ?.let { "${it}坐命 · ${c.juText}" } ?: "空宫坐命 · ${c.juText}",
                    )
                    KV("阳历", c.solarText)
                    KV("农历", c.lunarText)
                    KV("年干支", "${c.yearGanzhi}（正月初一换年）· ${c.yinYangGender}")
                    KV("命宫 / 身宫", "${ming?.ganzhi} / ${c.palaces.firstOrNull { it.isShenGong }?.ganzhi}")
                    KV("命主 / 身主", "${c.mingZhu} / ${c.shenZhu}")
                    c.currentDaxian?.let {
                        KV("现走大限", "${it.name}限（虚岁 ${it.daXianStart}-${it.daXianStart + 9}）")
                    }
                    PlainNote(ZiweiEngine.mingPlain(c) + "。" + ZiweiEngine.juPlain(c.ju) + "。")
                    if (c.warnings.isNotEmpty()) {
                        Text(
                            "注意：${c.warnings.joinToString("；")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Reveal(1) {
                Column {
                    ZiweiGridCard(c)
                    Spacer(Modifier.height(10.dp))
                    PlainNote(
                        "宫位是人生的 12 个房间：命宫看你自己，财帛看钱的来去，官禄看事业舞台，夫妻看感情婚姻；" +
                            "格子里命宫带边框，带「身」的是身宫，格内末行数字是这十年的大限起始岁",
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Reveal(2) {
                AiInterpretSection(
                    facts = ZiweiEngine.formatReport(c),
                    moduleHint = ZIWEI_HINT,
                    onGoSettings = onGoSettings,
                    module = "紫微",
                    inputSummary = "${c.solarText} ${c.shichen}时 ${c.sex} · ${c.juText}",
                    followUps = listOf("官禄事业", "财帛财运", "夫妻感情", "现走大限"),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 姻缘
// ---------------------------------------------------------------------------

@Composable
fun MarriageScreen(onGoSettings: () -> Unit) {
    var mode by rememberSaveable { mutableStateOf("八字合婚") }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberTabScroll("marriage"))
            .padding(16.dp),
    ) {
        PageHeader(tag = "YINYUAN · 合婚求签", title = "姻缘测算")
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("八字合婚", "求签问姻缘").forEach {
                FilterChip(selected = mode == it, onClick = { mode = it }, label = { Text(it) })
            }
        }
        Spacer(Modifier.height(12.dp))
        if (mode == "八字合婚") MarriageMatchSection(onGoSettings) else MarriageStickSection(onGoSettings)
    }
}

@Composable
private fun MarriageMatchSection(onGoSettings: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val savedA by InputMemoryStore.flow(context, "match.a.date").collectAsState(initial = null)
    val savedB by InputMemoryStore.flow(context, "match.b.date").collectAsState(initial = null)
    val savedAShichen by InputMemoryStore.flow(context, "match.a.shichen").collectAsState(initial = null)
    val savedBShichen by InputMemoryStore.flow(context, "match.b.shichen").collectAsState(initial = null)
    val savedASex by InputMemoryStore.flow(context, "match.a.sex").collectAsState(initial = null)
    val savedBSex by InputMemoryStore.flow(context, "match.b.sex").collectAsState(initial = null)
    var aShichenTouched by rememberSaveable { mutableStateOf<String?>(null) }
    var aSexTouched by rememberSaveable { mutableStateOf<String?>(null) }
    var bShichenTouched by rememberSaveable { mutableStateOf<String?>(null) }
    var bSexTouched by rememberSaveable { mutableStateOf<String?>(null) }
    val aShichen = aShichenTouched ?: savedAShichen ?: "未知"
    val aSex = aSexTouched ?: savedASex ?: "男"
    val bShichen = bShichenTouched ?: savedBShichen ?: "未知"
    val bSex = bSexTouched ?: savedBSex ?: "女"
    var err by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }
    val aBirth = rememberSaveable(saver = BirthInputStateSaver) { BirthInputState(savedA ?: "") }
    val bBirth = rememberSaveable(saver = BirthInputStateSaver) { BirthInputState(savedB ?: "") }
    LaunchedEffect(savedA) {
        if (!aBirth.touched) aBirth.solarDate = savedA.orEmpty()
    }
    LaunchedEffect(savedB) {
        if (!bBirth.touched) bBirth.solarDate = savedB.orEmpty()
    }
    val inputKey = listOf(aBirth.fingerprint(), aShichen, aSex, bBirth.fingerprint(), bShichen, bSex)
        .joinToString("|")

    Column {
        SectionCard {
            BirthInputField("甲方生日", aBirth)
            Spacer(Modifier.height(8.dp))
            ShichenChips("甲方时辰", aShichen) { aShichenTouched = it }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("男", "女").forEach {
                    FilterChip(selected = aSex == it, onClick = { aSexTouched = it }, label = { Text(it) })
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        SectionCard {
            BirthInputField("乙方生日", bBirth)
            Spacer(Modifier.height(8.dp))
            ShichenChips("乙方时辰", bShichen) { bShichenTouched = it }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("男", "女").forEach {
                    FilterChip(selected = bSex == it, onClick = { bSexTouched = it }, label = { Text(it) })
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                if (submitting) return@Button
                val requestedKey = inputKey
                scope.launch {
                    submitting = true
                    err = null
                    try {
                        val da = aBirth.resolve()
                        val db = bBirth.resolve()
                        val pair = withContext(Dispatchers.Default) {
                            val a = BaziEngine.compute(da, shichenIn = shichenOrNull(aShichen), sex = aSex)
                            val b = BaziEngine.compute(db, shichenIn = shichenOrNull(bShichen), sex = bSex)
                            a to b
                        }
                        val matchResult = withContext(Dispatchers.Default) {
                            MarriageEngine.match(pair.first, pair.second)
                        }
                        InputMemoryStore.save(context, "match.a.date", da.toString())
                        InputMemoryStore.save(context, "match.a.shichen", aShichen)
                        InputMemoryStore.save(context, "match.a.sex", aSex)
                        InputMemoryStore.save(context, "match.b.date", db.toString())
                        InputMemoryStore.save(context, "match.b.shichen", bShichen)
                        InputMemoryStore.save(context, "match.b.sex", bSex)
                        ChartHub.matchPair = pair
                        ChartHub.match = matchResult
                        ChartHub.matchInput = requestedKey
                        ChartHub.saveSnapshot(
                            context, "match", requestedKey,
                            ResultPayload.Match(pair.first, pair.second, matchResult),
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        err = e.message ?: "计算失败，请重试"
                    } finally {
                        submitting = false
                    }
                }
            },
            enabled = !submitting,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (submitting) "合婚计算中…" else "开始合婚") }
        err?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
        val p = ChartHub.matchPair
        val m = ChartHub.match
        if (p != null && m != null) {
            Spacer(Modifier.height(12.dp))
            StaleResultNotice(ChartHub.matchInput != null && ChartHub.matchInput != inputKey)
            Reveal(0) {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // count-up 微交互（「加灵魂」配方：一个会被记住的细节）
                        val shownTotal by animateIntAsState(
                            targetValue = m.total,
                            animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                            label = "matchTotal",
                        )
                        Text(
                            "$shownTotal",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(m.band, style = MaterialTheme.typography.titleMedium)
                            Text(m.bandNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    m.factors.forEach { f ->
                        KV("${f.dimension}（${f.weight}%）", "${f.score} 分")
                        f.notes.forEach { n ->
                            Text(
                                "· $n",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Reveal(1) {
                AiInterpretSection(
                    facts = MarriageEngine.matchReport(p.first, p.second, m),
                    moduleHint = MARRIAGE_HINT,
                    onGoSettings = onGoSettings,
                    module = "合婚",
                    inputSummary = "甲 ${p.first.solarText.substringBefore(' ')}(${p.first.sex}) × 乙 ${p.second.solarText.substringBefore(' ')}(${p.second.sex})",
                    followUps = listOf("相处建议", "长期发展"),
                )
            }
        }
    }
}

@Composable
private fun MarriageStickSection(onGoSettings: () -> Unit) {
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf("") }
    var question by rememberSaveable { mutableStateOf("") }
    var shaking by rememberSaveable { mutableStateOf(false) }

    Column {
        SectionCard {
            OutlinedTextField(
                value = name, onValueChange = { name = it },
                label = { Text("署名（可不填）") },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = question, onValueChange = { question = it },
                label = { Text("想问的姻缘问题") },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { if (!shaking) { ChartHub.stick = null; shaking = true } },
                enabled = !shaking,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (shaking) "摇签中…" else "摇签") }
        }
        if (shaking) {
            Spacer(Modifier.height(12.dp))
            SectionCard {
                val reduced = rememberReducedMotion()
                val transition = rememberInfiniteTransition(label = "shake")
                val rot by transition.animateFloat(
                    initialValue = if (reduced) 0f else -7f,
                    targetValue = if (reduced) 0f else 7f,
                    animationSpec = infiniteRepeatable(tween(90, easing = LinearEasing), RepeatMode.Reverse),
                    label = "rot",
                )
                Column(
                    Modifier
                        .fillMaxWidth()
                        .graphicsLayer { rotationZ = rot }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // 签支：高低错落插进筒里
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(18, 25, 21, 27, 17).forEach { h ->
                            Box(
                                Modifier
                                    .size(3.dp, h.dp)
                                    .background(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                        RoundedCornerShape(1.5.dp),
                                    ),
                            )
                        }
                    }
                    val tubeShape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 14.dp, bottomEnd = 14.dp)
                    Box(
                        Modifier
                            .offset(y = (-8).dp)
                            .size(52.dp, 56.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.surfaceContainerHigh,
                                        MaterialTheme.colorScheme.surfaceVariant,
                                    ),
                                ),
                                tubeShape,
                            )
                            .border(1.dp, MaterialTheme.colorScheme.outline, tubeShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("签", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "摇签中…",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LaunchedEffect(Unit) {
                    delay(1500)
                    val idx = ((LocalTime.now().hour + 1) / 2) % 12
                    val no = MarriageEngine.stickNo(name, question, idx, LocalDate.now())
                    val result = MarriageEngine.drawStick(no)
                    ChartHub.stick = result
                    ChartHub.saveSnapshot(context, "stick", "$name|$question", ResultPayload.Stick(result))
                    shaking = false
                }
            }
        }
        val s = ChartHub.stick
        if (s != null) {
            Spacer(Modifier.height(12.dp))
            Reveal(0) {
                SectionCard {
                    Text("第 ${s.no} 签 · ${s.grade}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    Text(s.poem, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    s.jieJie?.let {
                        Spacer(Modifier.height(8.dp))
                        Text("解签：$it", style = MaterialTheme.typography.bodySmall)
                    }
                    s.yinyuanJie?.let {
                        Spacer(Modifier.height(4.dp))
                        Text("姻缘：$it", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Reveal(1) {
                AiInterpretSection(
                    facts = MarriageEngine.stickReport(s.no, name, question),
                    moduleHint = STICK_HINT,
                    onGoSettings = onGoSettings,
                    module = "求签",
                    inputSummary = "第${s.no}签 · ${if (name.isBlank()) "匿名" else name}问「${question.ifBlank { "姻缘" }}」",
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 塔罗
// ---------------------------------------------------------------------------

@Composable
fun TarotScreen(onGoSettings: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var spreadName by rememberSaveable { mutableStateOf("三牌阵") }
    var question by rememberSaveable { mutableStateOf("") }
    var drawing by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    val inputKey = "$spreadName|${question.trim()}"

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberTabScroll("tarot"))
            .padding(16.dp),
    ) {
        PageHeader(tag = "TAROT · 六种牌阵", title = "塔罗占卜")
        Spacer(Modifier.height(12.dp))
        SectionCard {
            LabeledChips("牌阵", TarotEngine.SPREADS.map { it.name }, spreadName) { spreadName = it }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = question, onValueChange = { question = it },
                label = { Text("你想问什么（可不填）") },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    if (drawing) return@Button
                    val requestedKey = inputKey
                    val requestedSpread = spreadName
                    val requestedQuestion = question
                    scope.launch {
                        drawing = true
                        err = null
                        try {
                            val result = withContext(Dispatchers.Default) {
                                val spread = TarotEngine.SPREADS.first { it.name == requestedSpread }
                                TarotEngine.draw(spread.key, requestedQuestion)
                            }
                            ChartHub.tarot = result
                            ChartHub.tarotInput = requestedKey
                            ChartHub.saveSnapshot(context, "tarot", requestedKey, ResultPayload.Tarot(result))
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            err = e.message ?: "抽牌失败，请重试"
                        } finally {
                            drawing = false
                        }
                    }
                },
                enabled = !drawing,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (drawing) "抽牌中…" else "抽牌") }
            err?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
        }
        val r = ChartHub.tarot
        if (r != null) {
            val reduced = rememberReducedMotion()
            Spacer(Modifier.height(12.dp))
            StaleResultNotice(ChartHub.tarotInput != null && ChartHub.tarotInput != inputKey)
            Reveal(0) {
                SectionCard {
                    Text("${r.spreadName} · ${r.cards.size} 张", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(
                        if (r.question.isBlank()) "问题：（未填写）" else "问题：${r.question}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    // 结论金句：首张大阿卡纳为核心牌，无大卡则取第一张
                    val keyCard = r.cards.firstOrNull { it.isMajor } ?: r.cards.first()
                    ResultHeadline("核心牌：${keyCard.card}（${keyCard.orientation} · ${keyCard.position}）")
                    Spacer(Modifier.height(2.dp))
                    r.cards.chunked(5).forEachIndexed { rowIdx, rowCards ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                        ) {
                            rowCards.forEachIndexed { colIdx, c ->
                                TarotCardView(c, stagger = (rowIdx * 5 + colIdx) * 130, drawKey = r, reduced = reduced)
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "抽牌种子 ${r.seed} · 时段 ${r.timeFactor}（同种子同时段可复现本局）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Reveal(1) {
                AiInterpretSection(
                    facts = tarotFacts(r),
                    moduleHint = TAROT_HINT,
                    onGoSettings = onGoSettings,
                    module = "塔罗",
                    inputSummary = "${r.spreadName} · ${if (r.question.isBlank()) "未填问题" else r.question}",
                )
            }
        }
    }
}

private fun tarotFacts(r: TarotEngine.DrawResult): String {
    val lines = ArrayList<String>()
    lines.add("## 抽牌结果")
    lines.add("- 牌阵：${r.spreadName}（${r.cards.size} 张）")
    lines.add("- 问题：${if (r.question.isBlank()) "（未填写）" else r.question}")
    lines.add(
        "- 时段能量：${when (r.timeFactor) {
            "morning" -> "清晨（火、风元素增强）"
            "afternoon" -> "午后（水、土元素增强）"
            else -> "夜晚（大阿卡纳增强）"
        }}",
    )
    when (r.spreadKey) {
        "moon" -> lines.add("- 牌阵语义：新月=意图种子、上弦=行动考验、满月=觉察显现、下弦=释放放下（月相旅程）")
        "three" -> lines.add("- 牌阵语义：默认读 过去/现在/未来；若问题关于两人关系，也可改读 你/对方/关系（说明你采用了哪种）")
        "single" -> lines.add("- 牌阵语义：单张作当日透镜，回答「此刻最需要看见什么」")
    }
    for (c in r.cards) {
        lines.add("- [${c.position}] ${c.card}（${c.orientation}${if (c.isMajor) "，大阿卡纳" else ""}）")
    }
    lines.add("")
    return lines.joinToString("\n")
}

@Composable
private fun TarotCardView(c: TarotEngine.DrawnCard, stagger: Int, drawKey: Any, reduced: Boolean = false) {
    var flipped by remember(drawKey) { mutableStateOf(false) }
    LaunchedEffect(drawKey) {
        if (reduced) {
            flipped = true
        } else {
            delay(stagger.toLong())
            flipped = true
        }
    }
    val angle by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = if (reduced) snap() else tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "flip",
    )
    val showFace = angle >= 90f
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (showFace) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .size(56.dp, 92.dp)
                .graphicsLayer {
                    cameraDistance = 24f * density
                    rotationY = if (showFace) angle - 180f else angle
                },
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                if (showFace) {
                    val nameMod = Modifier.padding(horizontal = 4.dp)
                    Text(
                        c.card,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = if (c.orientation == "逆位") nameMod.graphicsLayer { rotationZ = 180f } else nameMod,
                    )
                    if (c.orientation == "逆位") {
                        Text(
                            "逆",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.align(Alignment.TopEnd).padding(3.dp),
                        )
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(5.dp)
                            .border(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(6.dp)),
                    ) {
                        Icon(
                            Icons.Outlined.Star,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "天机",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 2.sp,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Column(Modifier.alpha(if (showFace) 1f else 0f)) {
            Text(c.position, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "${c.card} ${c.orientation}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 风水
// ---------------------------------------------------------------------------

/** 二十四山按八宫方位分组（坐山 BottomSheet 的分组列表，顺序依罗盘）。 */
private val SITTING_PALACES = listOf("坎", "艮", "震", "巽", "离", "坤", "兑", "乾")
private val SITTING_GROUPS: List<Pair<String, List<Char>>> = SITTING_PALACES.map { pal ->
    val dir = FengshuiEngine.PALACE_DIR[pal] ?: pal
    val mountains = FengshuiEngine.MOUNTAINS.toList().filter { FengshuiEngine.mountainPalace(it.toString()) == pal }
    "$dir（$pal 宫）" to mountains
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FengshuiScreen(onGoSettings: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val savedDate by InputMemoryStore.flow(context, "fengshui.date").collectAsState(initial = null)
    val savedSex by InputMemoryStore.flow(context, "fengshui.sex").collectAsState(initial = null)
    val savedSitting by InputMemoryStore.flow(context, "fengshui.sitting").collectAsState(initial = null)
    val savedDegrees by InputMemoryStore.flow(context, "fengshui.degrees").collectAsState(initial = null)
    val savedMoveIn by InputMemoryStore.flow(context, "fengshui.movein").collectAsState(initial = null)
    var sexTouched by rememberSaveable { mutableStateOf<String?>(null) }
    var sittingTouched by rememberSaveable { mutableStateOf<String?>(null) }
    var degreesTouched by rememberSaveable { mutableStateOf<String?>(null) }
    var moveInTouched by rememberSaveable { mutableStateOf<String?>(null) }
    var tiguaTouched by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val sex = sexTouched ?: savedSex ?: "男"
    val sitting = sittingTouched ?: savedSitting ?: "不填"
    val degrees = degreesTouched ?: savedDegrees ?: ""
    val moveIn = moveInTouched ?: savedMoveIn ?: ""
    val tigua = tiguaTouched ?: false
    var err by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }
    var lastDate by remember { mutableStateOf<String?>(null) }
    val birth = rememberSaveable(saver = BirthInputStateSaver) { BirthInputState(savedDate ?: "") }
    LaunchedEffect(savedDate) {
        if (!birth.touched) birth.solarDate = savedDate.orEmpty()
    }
    val inputKey = listOf(
        birth.fingerprint(), sex, sitting, degrees.trim(), moveIn.trim(), tigua,
    ).joinToString("|")

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberTabScroll("fengshui"))
            .padding(16.dp),
    ) {
        PageHeader(tag = "FENGSHUI · 堪舆方位", title = "风水堪舆")
        Spacer(Modifier.height(12.dp))
        SectionCard {
            BirthInputField("出生信息", birth)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("男", "女").forEach {
                    FilterChip(selected = sex == it, onClick = { sexTouched = it }, label = { Text(it) })
                }
            }
            Spacer(Modifier.height(8.dp))
            var showSitSheet by remember { mutableStateOf(false) }
            var showCompass by remember { mutableStateOf(false) }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                onClick = { showSitSheet = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("房屋坐山（大门朝向的对面）", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "不确定就选不填，只看命卦" + if (sitting != "不填") " · 当前坐$sitting" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                onClick = { showCompass = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("罗盘测向（推荐）", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        Text(
                            "站屋子中心，手机顶边指向大门，自动测坐山",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        Icons.Outlined.Explore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (showCompass) {
                CompassSitSheet(
                    onPick = { mountain, sitDeg ->
                        sittingTouched = mountain
                        degreesTouched = "%.1f".format(sitDeg)
                        showCompass = false
                    },
                    onDismiss = { showCompass = false },
                )
            }
            if (showSitSheet) {
                ModalBottomSheet(onDismissRequest = { showSitSheet = false }) {
                    Column(Modifier.padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
                        Text("选择房屋坐山", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "按罗盘实测坐山选择；不确定可选不填，仅看命卦八宅",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FilterChip(
                                selected = sitting == "不填",
                                onClick = { sittingTouched = "不填"; showSitSheet = false },
                                label = { Text("不填（只看命卦）") },
                            )
                        }
                        for ((dir, mountains) in SITTING_GROUPS) {
                            Spacer(Modifier.height(12.dp))
                            Text(dir, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                for (m in mountains) {
                                    val name = m.toString()
                                    val label = "$name（${FengshuiEngine.PALACE_DIR[FengshuiEngine.mountainPalace(name)]}）"
                                    FilterChip(
                                        selected = sitting == name,
                                        onClick = { sittingTouched = name; showSitSheet = false },
                                        label = { Text(label) },
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(28.dp))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = degrees, onValueChange = { degreesTouched = it },
                label = { Text("罗盘度数（可选，如 182.5，填了以度数为准）") },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = moveIn, onValueChange = { moveInTouched = it },
                label = { Text("入住/大修年份（可选，如 2018，用于定宅运）") },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = tigua, onClick = { tiguaTouched = !tigua },
                    label = { Text("用替卦排盘（兼向超 3° 时）") },
                )
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    if (submitting) return@Button
                    val requestedKey = inputKey
                    scope.launch {
                        submitting = true
                        err = null
                        try {
                            val d = birth.resolve()
                            val off = parseCompassDegreesOrNull(degrees)
                            val moveInYear = parseMoveInYearOrNull(moveIn)
                            val result = withContext(Dispatchers.Default) {
                                val mountain = when {
                                    off != null -> FengshuiEngine.degToMountain(off).first
                                    sitting != "不填" -> sitting.substring(0, 1)
                                    else -> null
                                }
                                val offForJian = off?.let { FengshuiEngine.degToMountain(it).second }
                                mountain to FengshuiEngine.bazhai(
                                    d, sex == "男", mountain, tigua, offForJian, moveInYear,
                                )
                            }
                            InputMemoryStore.save(context, "fengshui.date", d.toString())
                            InputMemoryStore.save(context, "fengshui.sex", sex)
                            InputMemoryStore.save(context, "fengshui.sitting", sitting)
                            InputMemoryStore.save(context, "fengshui.degrees", degrees.trim())
                            InputMemoryStore.save(context, "fengshui.movein", moveIn.trim())
                            lastDate = d.toString()
                            ChartHub.fengshui = result
                            ChartHub.fengshuiInput = requestedKey
                            ChartHub.saveSnapshot(
                                context, "fengshui", requestedKey,
                                ResultPayload.Fengshui(result.first, result.second),
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            err = e.message ?: "计算失败，请重试"
                        } finally {
                            submitting = false
                        }
                    }
                },
                enabled = !submitting,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (submitting) "分析中…" else "开始分析") }
            err?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
        }
        val h = ChartHub.fengshui
        if (h != null) {
            StaleResultNotice(ChartHub.fengshuiInput != null && ChartHub.fengshuiInput != inputKey)
            val (mountain, r) = h
            Spacer(Modifier.height(12.dp))
            Reveal(0) {
                SectionCard {
                    Text("命卦", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    // 结论金句：宅命配合 + 飞星格局，确定性推导
                    ResultHeadline(
                        listOfNotNull(
                            r.zhaiMingMatch?.let { if (it) "宅命相配" else "宅命不配" },
                            r.chart?.patterns?.firstOrNull()?.substringBefore("（"),
                        ).joinToString(" · ").ifEmpty { "${r.minGua.gua}命（${r.minGua.group}）" },
                    )
                    Spacer(Modifier.height(4.dp))
                    KV("出生年（立春分年）", "${r.minGua.year}年")
                    if (r.minGua.jigong.isNotEmpty()) KV("寄宫", r.minGua.jigong)
                    KV("本命卦", "${r.minGua.gua}（${r.minGua.number}数 · ${r.minGua.group}命）")
                    Spacer(Modifier.height(8.dp))
                    Text("命卦游年（八宅）", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    FengshuiEngine.YOUNIAN_ORDER.forEach { name ->
                        val gua = r.guaTable[name]
                        if (gua != null) {
                            KV(name, "${gua}方（${FengshuiEngine.PALACE_DIR[gua]}）· ${FengshuiEngine.YOUNIAN_NOTE[name] ?: ""}")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    KV("当前元运", "下元${r.currentYun}运（${r.yunRangeText}）")
                    r.chart?.let { if (it.yun != r.currentYun) KV("宅运（按入住年立极）", "${it.yun}运 · 宅运盘不随交运改变") }
                    KV("今年", "${r.yearGz}年（${r.yearShengxiao}）· 太岁在${r.yearZhi}")
                    val ys = r.yearSha
                    KV("岁破", ys.suipo)
                    KV("三煞", ys.sansha)
                    KV("流年五黄 / 二黑", "${ys.wuhuang}方 / ${ys.erhei}方")
                }
            }
            r.chart?.let { ch ->
                Spacer(Modifier.height(8.dp))
                Reveal(1) {
                    SectionCard {
                        Text(
                            "玄空飞星盘 · ${ch.yun}运 坐${ch.sit}向${ch.facing}${if (ch.tigua) "（替卦）" else ""}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(4.dp))
                        if (ch.patterns.isNotEmpty()) KV("格局", ch.patterns.joinToString("；"))
                        PlainNote("每宫三个数字 = 运星 / 山星 / 向星：山星管人丁健康，向星管财禄；当令的旺星落到坐山或向首，才算旺格局")
                        FengshuiEngine.PALACES_NINE.forEach { pal ->
                            KV(
                                "${pal}（${FengshuiEngine.PALACE_DIR[pal]}）",
                                "运${ch.yunpan[pal]} 山${ch.shan[pal]} 向${ch.xiang[pal]}",
                            )
                        }
                    }
                }
            }
            val ht = r.houseTable
            if (ht != null && r.houseGua != null && mountain != null) {
                Spacer(Modifier.height(8.dp))
                Reveal(2) {
                    SectionCard {
                        Text(
                            "宅卦 · 坐${mountain}山（${r.houseGua}宅 · ${r.houseGroup}）",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(4.dp))
                        r.zhaiMingMatch?.let {
                            KV(
                                "宅命配合",
                                if (it) "宅与命同为${r.minGua.group}，相配" else "东西四不合，宅命不配（详见解读）",
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        FengshuiEngine.YOUNIAN_ORDER.forEach { name ->
                            val gua = ht[name]
                            if (gua != null) KV(name, "${gua}方（${FengshuiEngine.PALACE_DIR[gua]}）")
                        }
                    }
                }
            }
            if (r.jian.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Reveal(3) {
                    SectionCard {
                        Text("立向提示", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(4.dp))
                        r.jian.forEach { Text("注意：$it", style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Reveal(4) {
                AiInterpretSection(
                    facts = FengshuiEngine.bazhaiReport(r, mountain),
                    moduleHint = FENGSHUI_HINT,
                    onGoSettings = onGoSettings,
                    module = "风水",
                    inputSummary = "${lastDate ?: "未填日期"} · $sex · ${if (mountain == null) "未填坐山" else "坐${mountain}山"}",
                    followUps = listOf("财位布局", "卧室床位", "书房书桌"),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 设置
// ---------------------------------------------------------------------------

private enum class SettingsSaveState { IDLE, SAVING, SAVED, ERROR }

@Composable
private fun CleanupChoice(text: String, checked: Boolean, enabled: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChecked),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onHistory: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loaded by produceState<LlmConfig?>(initialValue = null, context) {
        LlmConfigStore.flow(context).collect { value = it }
    }
    val saved = loaded ?: return
    val themeMode by remember { AppSettingsStore.flow(context) }.collectAsState(initial = "dark")
    val dynamicColor by remember { AppSettingsStore.dynamicColorFlow(context) }.collectAsState(initial = false)
    var provider by rememberSaveable { mutableStateOf(saved.provider) }
    var baseUrl by rememberSaveable { mutableStateOf(saved.baseUrl) }
    var apiKey by remember { mutableStateOf(saved.apiKey) }
    var model by rememberSaveable { mutableStateOf(saved.model) }
    var testing by remember { mutableStateOf(false) }
    var testJob by remember { mutableStateOf<Job?>(null) }
    var testOk by remember { mutableStateOf<Long?>(null) }
    var testedKey by remember { mutableStateOf<String?>(null) }
    var testErr by remember { mutableStateOf<String?>(null) }
    var saveState by remember { mutableStateOf(SettingsSaveState.IDLE) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var showClearKey by remember { mutableStateOf(false) }
    var showCleanup by remember { mutableStateOf(false) }
    var cleanupOptions by remember { mutableStateOf(LocalCleanupOptions()) }
    var cleanupBusy by remember { mutableStateOf(false) }
    var cleanupError by remember { mutableStateOf<String?>(null) }

    val draft = LlmConfig(baseUrl, apiKey, model, provider)
    val validationError = draft.validationError()
    val urlError = draft.baseUrlValidationError()
    val currentKey = listOf(provider, baseUrl.trim(), apiKey.trim(), model.trim()).joinToString("|")
    var persistedKey by remember {
        mutableStateOf(listOf(saved.provider, saved.baseUrl.trim(), saved.apiKey.trim(), saved.model.trim()).joinToString("|"))
    }
    val isDirty = currentKey != persistedKey
    val canTest = validationError == null && !testing
    val canSave = testOk != null && testedKey == currentKey && validationError == null &&
        !testing && saveState != SettingsSaveState.SAVING && isDirty

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text("设置", style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.height(12.dp))
        SectionCard {
            Text("模型服务", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                LLM_PRESETS.forEach { p ->
                    FilterChip(
                        selected = provider == p.id,
                        onClick = {
                            provider = p.id
                            baseUrl = p.baseUrl
                            model = p.model
                            testOk = null
                            testErr = null
                            saveState = SettingsSaveState.IDLE; saveError = null
                        },
                        label = { Text(p.name) },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = baseUrl, onValueChange = { baseUrl = it; testOk = null; testErr = null; saveState = SettingsSaveState.IDLE; saveError = null },
                label = { Text("API 地址（含版本路径）") },
                placeholder = { Text("https://api.deepseek.com/v1") },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                isError = baseUrl.isNotBlank() && urlError != null,
                supportingText = if (baseUrl.isNotBlank() && urlError != null) {
                    { Text(urlError) }
                } else null,
            )
            Spacer(Modifier.height(8.dp))
            var showKey by remember { mutableStateOf(false) }
            OutlinedTextField(
                value = apiKey, onValueChange = { apiKey = it; testOk = null; testErr = null; saveState = SettingsSaveState.IDLE; saveError = null },
                label = { Text("API Key") },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(onClick = { showKey = !showKey }) {
                        Text(if (showKey) "隐藏" else "显示", style = MaterialTheme.typography.labelMedium)
                    }
                },
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Key 由系统密钥库加密保护，不会以明文写入配置。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { showClearKey = true },
                    enabled = apiKey.isNotBlank(),
                ) { Text("清除 Key") }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = model, onValueChange = { model = it; testOk = null; testErr = null; saveState = SettingsSaveState.IDLE; saveError = null },
                label = { Text("模型名") },
                placeholder = { Text("deepseek-chat / glm-4-flash / qwen-plus …") },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        if (testing) return@OutlinedButton
                        val keyAtClick = currentKey
                        testing = true
                        testOk = null
                        testErr = null
                        testJob = scope.launch {
                            try {
                                val res = LlmClient.test(draft)
                                res.onSuccess { testOk = it; testedKey = keyAtClick }
                                    .onFailure { testErr = LlmClient.friendlyError(it) }
                            } finally {
                                testing = false
                            }
                        }
                    },
                    enabled = canTest,
                ) { Text(if (testing) "测试中…" else "测试连接") }
                if (testing) {
                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                    TextButton(onClick = { testJob?.cancel() }) { Text("取消") }
                }
            }
            testOk?.let {
                Spacer(Modifier.height(6.dp))
                Text("连接成功 · ${it}ms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            testErr?.let {
                Spacer(Modifier.height(6.dp))
                Text("连接失败：$it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
            if (isDirty || saveState == SettingsSaveState.SAVING || saveState == SettingsSaveState.ERROR) {
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (!canSave) return@Button
                        val configAtClick = draft
                        val keyAtClick = currentKey
                        saveState = SettingsSaveState.SAVING
                        saveError = null
                        scope.launch {
                            try {
                                LlmConfigStore.save(context, configAtClick)
                                persistedKey = keyAtClick
                                saveState = SettingsSaveState.SAVED
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                saveState = SettingsSaveState.ERROR
                                saveError = "保存失败，请检查本机存储后重试"
                            }
                        }
                    },
                    enabled = canSave,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (saveState == SettingsSaveState.SAVING) "保存中…" else if (saveState == SettingsSaveState.ERROR) "重试保存" else "保存") }
            }
            if (testOk == null && !testing) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "填好后先「测试连接」，通过后即可保存。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (testOk != null && testedKey != currentKey) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "配置已修改，请重新测试后再保存。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (saveState == SettingsSaveState.SAVED) {
                Spacer(Modifier.height(6.dp))
                Text("已保存 · Key 已由系统密钥库加密保护", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            saveError?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
        }
        Spacer(Modifier.height(12.dp))
        SectionCard {
            Text("主题", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf("system" to "跟随系统", "dark" to "深色", "light" to "浅色").forEach { (v, name) ->
                    FilterChip(
                        selected = themeMode == v,
                        onClick = { scope.launch { AppSettingsStore.save(context, v) } },
                        label = { Text(name) },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            FilterChip(
                selected = dynamicColor,
                onClick = { scope.launch { AppSettingsStore.saveDynamicColor(context, !dynamicColor) } },
                label = { Text("Material You 动态取色") },
            )
            Text(
                "开启后跟随系统壁纸配色（Android 12+ 生效），关闭使用天机默认青玉配色。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(12.dp))
        ModuleCard(Icons.Outlined.History, "解读历史", "过往的 AI 解读记录", onHistory)
        Spacer(Modifier.height(12.dp))
        SectionCard {
            Text("本机数据", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            Text(
                "可分类清理解读历史、输入记忆、模型配置与结果快照。主题和使用须知确认会保留。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = { cleanupError = null; showCleanup = true }, modifier = Modifier.fillMaxWidth()) {
                Text("清理本机数据")
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "出生信息只保存在本机；发送给 LLM 的仅为排盘所需最小字段；解读记录同样仅保存在本机。所有解读仅供娱乐参考。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (showCleanup) {
        AlertDialog(
            onDismissRequest = { if (!cleanupBusy) showCleanup = false },
            title = { Text("清理本机数据") },
            text = {
                Column {
                    Text("请选择要清理的内容。此操作无法撤销，但不会清除主题偏好。")
                    Spacer(Modifier.height(8.dp))
                    CleanupChoice("解读历史", cleanupOptions.history, !cleanupBusy) { cleanupOptions = cleanupOptions.copy(history = it) }
                    CleanupChoice("输入记忆（生日、坐山等）", cleanupOptions.inputs, !cleanupBusy) { cleanupOptions = cleanupOptions.copy(inputs = it) }
                    CleanupChoice("模型配置与 API Key", cleanupOptions.model, !cleanupBusy) { cleanupOptions = cleanupOptions.copy(model = it) }
                    CleanupChoice("结果快照（上次测算结果）", cleanupOptions.snapshots, !cleanupBusy) { cleanupOptions = cleanupOptions.copy(snapshots = it) }
                    cleanupError?.let {
                        Spacer(Modifier.height(8.dp))
                        Text("清理未完成：$it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (cleanupBusy) return@TextButton
                        val optionsAtClick = cleanupOptions
                        cleanupBusy = true
                        cleanupError = null
                        scope.launch {
                            try {
                                LocalDataManager.clear(context, optionsAtClick)
                                if (optionsAtClick.model) {
                                    provider = ""
                                    baseUrl = ""
                                    apiKey = ""
                                    model = ""
                                    persistedKey = "|||"
                                    testOk = null
                                    testedKey = null
                                    testErr = null
                                    saveState = SettingsSaveState.IDLE
                                }
                                if (optionsAtClick.snapshots) ChartHub.clear()
                                showCleanup = false
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                cleanupError = "本机存储暂时不可用，请稍后重试"
                            } finally {
                                cleanupBusy = false
                            }
                        }
                    },
                    enabled = !cleanupBusy &&
                        (cleanupOptions.history || cleanupOptions.inputs || cleanupOptions.model || cleanupOptions.snapshots),
                ) { Text(if (cleanupBusy) "清理中…" else "确认清理", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showCleanup = false }, enabled = !cleanupBusy) { Text("取消") }
            },
        )
    }

    if (showClearKey) {
        AlertDialog(
            onDismissRequest = { showClearKey = false },
            title = { Text("清除本机 API Key？") },
            text = { Text("清除后需要重新填写并测试连接，其他模型配置会保留。") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        try {
                            LlmConfigStore.clearApiKey(context)
                            apiKey = ""
                            persistedKey = listOf(provider, baseUrl.trim(), "", model.trim()).joinToString("|")
                            testOk = null
                            testedKey = null
                            testErr = null
                            saveState = SettingsSaveState.IDLE; saveError = null
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            saveState = SettingsSaveState.IDLE
                            saveError = "Key 清除失败，请稍后重试"
                        }
                    }
                    showClearKey = false
                }) { Text("确认清除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearKey = false }) { Text("取消") }
            },
        )
    }
}

// ---------------------------------------------------------------------------
// 解读历史
// ---------------------------------------------------------------------------

private fun historyTime(t: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(java.util.Date(t))

@Composable
fun HistoryScreen(onBack: () -> Unit, onExplore: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val history by remember { HistoryStore.flow(context) }.collectAsState(initial = null)
    val entries = (history as? HistoryState.Ready)?.entries.orEmpty()
    var showClearDialog by remember { mutableStateOf(false) }
    var deleteId by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text("解读历史", style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.height(12.dp))
        when (val state = history) {
            null -> SectionCard {
                CircularProgressIndicator(Modifier.size(24.dp))
                Spacer(Modifier.height(8.dp))
                Text("正在读取本机记录…", style = MaterialTheme.typography.bodySmall)
            }
            HistoryState.Corrupt -> SectionCard {
                Text("历史记录读取失败", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(6.dp))
                Text(
                    "记录文件可能已损坏。天机不会把它显示成空历史；你可以清理后重新使用。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = { showClearDialog = true }, modifier = Modifier.fillMaxWidth()) { Text("清理损坏记录") }
            }
            is HistoryState.Ready -> if (entries.isEmpty()) {
                SectionCard {
                    Text("还没有解读记录", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "完成一次 AI 解读后，结果会自动收进这里，方便你之后回看。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onExplore, modifier = Modifier.fillMaxWidth()) { Text("去今日看看") }
                }
            }
        }
        entries.forEach { e ->
            var open by remember(e.id) { mutableStateOf(false) }
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        e.module,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        historyTime(e.time),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = { deleteId = e.id }) { Text("删除") }
                }
                Spacer(Modifier.height(4.dp))
                Text(e.input.ifBlank { "（无输入）" }, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                if (open) InterpretationBody(e.result) else Text(
                    shareableText(e.result),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                )
                TextButton(onClick = { open = !open }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                    Text(if (open) "收起" else "展开全文")
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        if (entries.isNotEmpty()) {
            OutlinedButton(
                onClick = { showClearDialog = true },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("清空记录", color = MaterialTheme.colorScheme.error) }
        }
    }

    deleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text("删除这条记录？") },
            text = { Text("删除后无法恢复，其他记录不会受影响。") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { HistoryStore.delete(context, id) }
                    deleteId = null
                }) { Text("确认删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteId = null }) { Text("取消") }
            },
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("清空全部解读记录？") },
            text = { Text("清空后无法恢复。出生信息和模型配置不会受影响。") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { HistoryStore.clear(context) }
                    showClearDialog = false
                }) {
                    Text("确认清空", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("取消") }
            },
        )
    }
}
