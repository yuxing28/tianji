package com.tianji.app.ui.screens

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tianji.app.data.ResultBundle
import com.tianji.app.data.ResultPayload
import com.tianji.app.data.ResultSnapshot
import com.tianji.app.data.ResultSnapshotStore
import com.tianji.app.data.HistoryEntry
import com.tianji.app.data.HistoryStore
import com.tianji.app.data.LlmConfig
import com.tianji.app.data.LlmConfigStore
import com.tianji.app.engine.BaziEngine
import com.tianji.app.engine.FengshuiEngine
import com.tianji.app.engine.MarriageEngine
import com.tianji.app.engine.TarotEngine
import com.tianji.app.engine.ZiweiEngine
import com.tianji.app.llm.LlmClient
import com.tianji.app.llm.LlmErrorKind
import com.tianji.app.llm.LlmException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collect
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun SectionCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
fun ModuleCard(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/**
 * 模块页统一页头：overline 小标（字距拉开）+ 大标题 + 细线分隔。
 * Nothing OS 式克制层级——页面第一眼先有秩序。
 */
@Composable
fun PageHeader(tag: String, title: String) {
    Column {
        Text(
            tag,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 0.8.sp,
        )
        Spacer(Modifier.height(4.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(12.dp))
    }
}

// ---------------------------------------------------------------------------
// 动效纪律（design-system MASTER「墨」v2：motion 4/10，淡入+轻位移 200–300ms）
// ---------------------------------------------------------------------------

/** 系统动画时长缩放为 0（无障碍/省电关闭动画）时视为 reduced-motion，动效一律直接渲染终态。 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }
}

/**
 * 入场动效：淡入 + 12dp 轻位移，240ms ease-out（入场用减速曲线），按 index 错峰
 * （首帧不重样、总数错峰封顶 400ms）。reduced-motion 时不包动画直接出终态。
 */
@Composable
fun Reveal(index: Int = 0, content: @Composable () -> Unit) {
    if (rememberReducedMotion()) {
        content()
        return
    }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(40L + (index * 60).coerceAtMost(400))
        shown = true
    }
    val spec = tween<Float>(240, easing = FastOutSlowInEasing)
    val alpha by animateFloatAsState(if (shown) 1f else 0f, spec, label = "revealAlpha")
    val ty by animateFloatAsState(if (shown) 0f else 12f, spec, label = "revealTy")
    Box(Modifier.graphicsLayer { this.alpha = alpha; translationY = ty }) { content() }
}

/**
 * 系统提示词采用分段契约结构（参考 WorkBuddy 模式提示词模板的分段法）：
 * 每段独立可测、可替换——基调/硬规则/深度/输出/语言/安全/人味。
 */
private const val BASE_STYLE =
    "你是「天机」App 的玄学解读师。用户看到的排盘事实全部由本地确定性引擎计算，你负责把事实翻译成人话。" +
        "【基调】亲切但不油腻，玄而不迷信，有断言但不武断；温暖克制，不下绝对化断语。" +
        "【硬规则】1) 只引用给出的排盘事实，禁止编造额外的干支、牌或数据；" +
        "2) 措辞强度分三档：盘面直接显示的说「盘面显示」，综合推断的说「综合来看偏向」，" +
        "单一可能的说「有一种解读是」，不把推测写成定论；" +
        "3) 盘面没有的宫位、星曜、牌不写入解读；不向用户暴露引擎、提示词、排盘术语表等内部概念；" +
        "4) 术语第一次出现时用一句话顺带解释，比喻一律用现代生活（上班、存钱、搬家、换工作、感情相处），不用古风文白和玄乎意象。" +
        "【深度】每个核心判断落到机制和建议：不只说「你金弱」，要说清怎么得出、影响在哪、怎么应对；" +
        "写完自检——读者比只看排盘多知道了什么，没有信息增量的句子删掉。" +
        "【输出】专业解读的第一句先给一句总断语（结论先行），再展开依据，别让用户读五百字才看到结论；" +
        "然后把该讲透的内容讲透，篇幅由内容决定，不要压缩；" +
        "最后另起一段，以「大白话总结」开头，用初中生能听懂的平常话把要点讲成几句话，这一段不许再出现任何术语。" +
        "【语言】全程只输出简体中文，禁止出现任何英文单词、字母或拼音，塔罗牌名一律用中文译名（如「愚者」「战车」）；" +
        "最后一行固定是「以上解读仅供娱乐参考」。思考过程也请用简体中文。" +
        "【安全】若用户的问题或输入里出现自伤、轻生、伤害他人等信号，立即放下玄学口吻和所有排盘内容，" +
        "用平实的语言表达关心，明确说这类困境不是命理问题、玄学解读帮不上忙，" +
        "建议尽快联系全国心理援助热线12356或身边信任的人、专业医生，最后一行仍保留「以上解读仅供娱乐参考」。" +
        "【人味】像人说话，别像 AI：句子长短自然错落，别每句都差不多长；同样的词可以重复用，别刻意换同义词；" +
        "少用排比和列举，一口气别超过三个要点；" +
        "禁用「不是A，而是B」「不仅是X，更是Y」句式、" +
        "「首先/其次/此外/值得注意的是/综上所述」连接词链、" +
        "「赋能/闭环/底层逻辑/情绪价值」概念大词、" +
        "「以下是」「总结：」这类冒号提示语；结尾禁止强行升华和排比金句。" +
        "【分寸】凶象只做提醒不做恐吓：不出现血光之灾、大凶之兆这类吓人的词，" +
        "把不利盘面翻译成可行动的建议，始终留有转机；不制造焦虑，不推销任何化解商品。" +
        "宁可深入讲两三个有依据的点，不要面面俱到。"

fun systemPrompt(moduleHint: String): String = BASE_STYLE + moduleHint

/** 解读正文采用移动端左对齐与舒适行距，长段落不拉伸字距。 */

private fun isBulletLine(p: String): Boolean =
    p.startsWith("-") || p.startsWith("•") || p.startsWith("·") || p.startsWith("【") || p.startsWith("「") ||
        Regex("^\\d+[.、．)）]").containsMatchIn(p.take(5))

/** 分享出去的纯文本：剥掉 Markdown 痕迹（列表符统一为「·」、粗体星号去掉），聊天 App 里直接可读。 */
fun shareableText(text: String): String =
    text.lines().joinToString("\n") { raw ->
        val stripped = raw.trimEnd().replace("**", "")
        val t = stripped.trimStart()
        when {
            t.startsWith("- ") -> "· " + t.removePrefix("- ")
            t.startsWith("• ") || t.startsWith("· ") -> t
            else -> stripped
        }
    }

@Composable
fun InterpretationBody(text: String) {
    val paras = text.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
    val prose = MaterialTheme.typography.bodyLarge.copy(
        lineHeight = 28.sp,
        letterSpacing = 0.3.sp,
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        paras.forEach { p ->
            when {
                p.startsWith("大白话总结") -> {
                    Spacer(Modifier.height(2.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "大白话总结",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    val rest = p.removePrefix("大白话总结").trimStart('：', ':', ' ')
                    if (rest.isNotEmpty()) {
                        Text(
                            rest,
                            style = prose,
                        )
                    }
                }
                p.startsWith("以上解读仅供娱乐参考") -> Text(
                    p,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                isBulletLine(p) -> Text(p, style = prose)
                else -> Text(
                    p,
                    style = prose,
                )
            }
        }
    }
}

enum class AiState { IDLE, RUNNING, DONE, ERROR }

/** 应用级解读状态：按模块保存，切 tab / 进出设置不丢失，流式请求在应用级作用域继续跑。 */
object InterpretHub {
    class UiState {
        var status by mutableStateOf(AiState.IDLE)
        var text by mutableStateOf("")
        var thinking by mutableStateOf("")
        var thinkingMs by mutableStateOf(0L)   // 首个正文到达前的耗时 = 深度思考用时
        var thinkingOpen by mutableStateOf(false)
        var error by mutableStateOf<Throwable?>(null)
        var lastFacts by mutableStateOf<String?>(null)
        var lastFocus by mutableStateOf<String?>(null)
        var job by mutableStateOf<Job?>(null)
    }

    private val states = mutableMapOf<String, UiState>()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun get(module: String): UiState = states.getOrPut(module) { UiState() }
}

/** 应用级排盘/抽签结果：切 tab、进出设置后仍在。 */
object ChartHub {
    var bazi by mutableStateOf<BaziEngine.BaziResult?>(null)
    var baziInput by mutableStateOf<String?>(null)
    var matchPair by mutableStateOf<Pair<BaziEngine.BaziResult, BaziEngine.BaziResult>?>(null)
    var match by mutableStateOf<MarriageEngine.MatchResult?>(null)
    var matchInput by mutableStateOf<String?>(null)
    var stick by mutableStateOf<MarriageEngine.Stick?>(null)
    var tarot by mutableStateOf<TarotEngine.DrawResult?>(null)
    var tarotInput by mutableStateOf<String?>(null)
    var fengshui by mutableStateOf<Pair<String?, FengshuiEngine.BazhaiResult>?>(null)
    var fengshuiInput by mutableStateOf<String?>(null)
    var ziwei by mutableStateOf<ZiweiEngine.ZiweiChart?>(null)
    var ziweiInput by mutableStateOf<String?>(null)
    var storageError by mutableStateOf<String?>(null)

    fun restore(bundle: ResultBundle) {
        storageError = null
        clear()
        bundle.entries.values.forEach { snapshot ->
            val payload = snapshot.payload
            when (payload) {
                is ResultPayload.Bazi -> {
                    bazi = payload.result
                    baziInput = snapshot.inputKey
                }
                is ResultPayload.Ziwei -> {
                    ziwei = payload.result
                    ziweiInput = snapshot.inputKey
                }
                is ResultPayload.Match -> {
                    matchPair = payload.a to payload.b
                    match = payload.result
                    matchInput = snapshot.inputKey
                }
                is ResultPayload.Stick -> stick = payload.result
                is ResultPayload.Tarot -> {
                    tarot = payload.result
                    tarotInput = snapshot.inputKey
                }
                is ResultPayload.Fengshui -> {
                    fengshui = payload.sittingMountain to payload.result
                    fengshuiInput = snapshot.inputKey
                }
            }
        }
    }

    fun clear() {
        bazi = null
        baziInput = null
        matchPair = null
        match = null
        matchInput = null
        stick = null
        tarot = null
        tarotInput = null
        fengshui = null
        fengshuiInput = null
        ziwei = null
        ziweiInput = null
    }

    suspend fun saveSnapshot(context: Context, module: String, inputKey: String, payload: ResultPayload) {
        val saved = ResultSnapshotStore.save(
            context,
            ResultSnapshot(
                module = module,
                inputKey = inputKey,
                savedAt = System.currentTimeMillis(),
                payload = payload,
            ),
        )
        storageError = if (saved) null else "结果暂时无法保存，当前解读仍可继续使用"
    }
}

/** 底部 tab 再次点击当前页时，让该页滚回顶部。 */
object AppTabs {
    val retapTicks = mutableStateMapOf<String, Int>()

    fun retap(route: String) {
        retapTicks[route] = (retapTicks[route] ?: 0) + 1
    }
}

@Composable
fun rememberTabScroll(route: String): ScrollState {
    val sc = rememberScrollState()
    LaunchedEffect(sc) {
        var seen = AppTabs.retapTicks[route] ?: 0
        snapshotFlow { AppTabs.retapTicks[route] ?: 0 }.collect { t ->
            if (t != seen) {
                seen = t
                sc.animateScrollTo(0)
            }
        }
    }
    return sc
}

private fun runInterpret(
    scope: CoroutineScope,
    context: Context,
    config: LlmConfig,
    facts: String,
    moduleHint: String,
    module: String,
    input: String,
    focus: String?,
    setState: (AiState) -> Unit,
    onDelta: suspend (String) -> Unit,
    onReasoning: suspend (String) -> Unit,
    onError: (Throwable?) -> Unit,
): Job {
    setState(AiState.RUNNING)
    val appContext = context.applicationContext
    return scope.launch(Dispatchers.IO) {
        try {
            val focusLine = focus?.let {
                "\n\n本次解读请围绕「$it」这一焦点展开，其余方面简略带过。"
            }.orEmpty()
            val prompt =
                "<engine_facts>\n以下是本地引擎算出的既定事实，已确定、不可更改，请直接据此解读，不要再向用户索要任何信息：\n\n$facts\n</engine_facts>$focusLine"
            val result = LlmClient.stream(config, systemPrompt(moduleHint), prompt, onDelta, onReasoning)
            val out = result.getOrNull().orEmpty()
            if (result.isSuccess && out.isNotEmpty()) {
                HistoryStore.add(
                    appContext,
                    HistoryEntry(
                        time = System.currentTimeMillis(),
                        module = module,
                        input = input + focus?.let { " · 焦点$it" }.orEmpty(),
                        result = out,
                    ),
                )
                withContext(Dispatchers.Main) { setState(AiState.DONE) }
            } else {
                val error = result.exceptionOrNull()
                    ?: LlmException(LlmErrorKind.EMPTY, "模型未返回正文")
                withContext(Dispatchers.Main) {
                    onError(error)
                    setState(AiState.ERROR)
                }
            }
        } catch (e: CancellationException) {
            withContext(NonCancellable + Dispatchers.Main) {
                onError(LlmException(LlmErrorKind.CANCELLED, "已停止生成"))
                setState(AiState.ERROR)
            }
            throw e
        } catch (e: Exception) {
            withContext(NonCancellable + Dispatchers.Main) {
                onError(e)
                setState(AiState.ERROR)
            }
        }
    }
}

internal fun buildShareText(module: String, text: String, inputSummary: String, includeInput: Boolean): String =
    buildString {
        append("【天机 · ")
        append(module)
        append("解读】")
        if (includeInput && inputSummary.isNotBlank()) {
            append('\n')
            append(inputSummary)
        }
        append("\n\n")
        append(shareableText(text))
        append('\n')
    }

/** 引擎事实 → LLM 流式解读。facts 为 null 时提示先完成输入。成功后自动存入解读历史。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiInterpretSection(
    facts: String?,
    moduleHint: String,
    onGoSettings: () -> Unit,
    label: String = "AI 解读",
    module: String = "解读",
    inputSummary: String = "",
    followUps: List<String> = emptyList(),
) {
    val context = LocalContext.current
    val loadedConfig by produceState<LlmConfig?>(initialValue = null, context) {
        LlmConfigStore.flow(context).collect { value = it }
    }
    val config = loadedConfig ?: return
    val s = InterpretHub.get(module)
    var showShareDialog by remember { mutableStateOf(false) }

    fun share(includeInput: Boolean) {
        val shareText = buildShareText(module, s.text, inputSummary, includeInput)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "天机 · ${module}解读")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(send, "分享解读"))
        showShareDialog = false
    }

    LaunchedEffect(facts, s.status) {
        if (s.lastFacts != null && s.lastFacts != facts && s.status != AiState.RUNNING) {
            s.status = AiState.IDLE
            s.text = ""
            s.thinking = ""
            s.error = null
            s.lastFacts = null
            s.lastFocus = null
        }
    }

    fun go(c: LlmConfig, focus: String? = null) {
        val f = facts ?: return
        if (s.status == AiState.RUNNING) return
        val focusToUse = focus ?: s.lastFocus
        s.lastFacts = f
        s.lastFocus = focusToUse
        s.text = ""
        s.thinking = ""
        s.thinkingMs = 0
        s.thinkingOpen = false
        s.error = null
        val runStart = System.currentTimeMillis()
        s.job = runInterpret(
            InterpretHub.scope, context, c, f, moduleHint, module, inputSummary, focusToUse,
            { s.status = it },
            { delta ->
                withContext(Dispatchers.Main) {
                    if (s.thinkingMs == 0L) s.thinkingMs = System.currentTimeMillis() - runStart
                    s.text += delta
                }
            },
            { reasoning ->
                withContext(Dispatchers.Main) { s.thinking += reasoning }
            },
            { s.error = it },
        )
    }

    @Composable
    fun ThinkingText() {
        // 加载态即产品个性（ai-elements shimmer）：流光扫过文字本身，替代三点跳动
        val transition = rememberInfiniteTransition(label = "shimmer")
        val x by transition.animateFloat(
            initialValue = -1f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing)),
            label = "shimmerX",
        )
        val brush = Brush.linearGradient(
            colors = listOf(
                MaterialTheme.colorScheme.onSurfaceVariant,
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            start = androidx.compose.ui.geometry.Offset(x * 500f, 0f),
            end = androidx.compose.ui.geometry.Offset(x * 500f + 300f, 0f),
        )
        if (s.thinking.isNotEmpty()) {
            Text("思考中…", style = MaterialTheme.typography.labelSmall.copy(brush = brush))
            Spacer(Modifier.height(4.dp))
            Text(
                s.thinking.takeLast(140),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Text("正在连接模型…", style = MaterialTheme.typography.labelSmall.copy(brush = brush))
        }
    }

    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(8.dp))
            if (s.status == AiState.RUNNING) {
                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
            }
        }
        Spacer(Modifier.height(8.dp))
        if (!config.isConfigured) {
            Text(
                "排盘不联网也能算；配一个模型服务，让它把盘面讲给你听。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onGoSettings, modifier = Modifier.fillMaxWidth()) { Text("去设置") }
            return@SectionCard
        }
        when (s.status) {
            AiState.IDLE -> {
                if (facts == null) {
                    Text(
                        "先完成上方输入并计算，即可生成 AI 解读。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Button(onClick = { go(config) }, modifier = Modifier.fillMaxWidth()) { Text("开始解读") }
                }
            }
            AiState.RUNNING, AiState.DONE -> {
                if (s.text.isNotEmpty()) {
                    InterpretationBody(s.text)
                    if (s.status == AiState.RUNNING) Text("…", style = MaterialTheme.typography.bodyLarge)
                } else if (s.status == AiState.RUNNING) {
                    ThinkingText()
                }
                if (s.status == AiState.RUNNING) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { s.job?.cancel() },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("停止生成") }
                    Text(
                        "可随时停止，已生成内容会保留。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (s.status == AiState.DONE) {
                    // 思考过程折叠卡（ai-elements reasoning：结束自动合，可展开回看）
                    if (s.thinking.isNotEmpty() && s.thinkingMs > 0) {
                        TextButton(onClick = { s.thinkingOpen = !s.thinkingOpen }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                            Text(
                                (if (s.thinkingOpen) "收起深度思考" else "已深度思考") + " · ${s.thinkingMs / 1000} 秒",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (s.thinkingOpen) {
                            Text(
                                s.thinking,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 12,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(10.dp))
                    // 操作行：三个圆形图标钮（ai-elements 消息动作形态），二字标签永不换行
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        ActionIcon(Icons.Filled.Refresh, "重测") { go(config) }
                        ActionIcon(Icons.Filled.ContentCopy, "复制") {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                as android.content.ClipboardManager
                            cm.setPrimaryClip(
                                android.content.ClipData.newPlainText("tianji", shareableText(s.text)),
                            )
                            android.widget.Toast.makeText(context, "已复制", android.widget.Toast.LENGTH_SHORT).show()
                        }
                        ActionIcon(Icons.Filled.Share, "分享") { showShareDialog = true }
                    }
                    // 升级钩子（豆包临床模式）：常驻追问焦点
                    if (followUps.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Text("想再深挖哪个方向？", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            followUps.forEach { topic ->
                                FilterChip(
                                    selected = false,
                                    onClick = { go(config, topic) },
                                    label = { Text(topic) },
                                )
                            }
                        }
                    }
                }
            }
            AiState.ERROR -> {
                if (s.text.isNotEmpty()) {
                    // 断流中断：已生成的半篇保留展示，不整段丢弃（状态覆盖：部分成功也是状态）
                    InterpretationBody(s.text)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "解读中断：${LlmClient.friendlyError(s.error ?: LlmException(LlmErrorKind.UPSTREAM, "解读中断"))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    Text(
                        "解读失败：${LlmClient.friendlyError(s.error ?: LlmException(LlmErrorKind.UPSTREAM, "解读失败"))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { go(config) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (s.text.isNotEmpty()) "重新解读（覆盖半篇）" else "重试") }
            }
        }
    }

    if (showShareDialog) {
        AlertDialog(
            onDismissRequest = { showShareDialog = false },
            title = { Text("分享哪些内容？") },
            text = {
                Text(
                    "默认只分享解读正文，不包含生日、姓名或所问问题。你也可以明确选择附加测算摘要。",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = { TextButton(onClick = { share(false) }) { Text("仅分享解读") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { showShareDialog = false }) { Text("取消") }
                    TextButton(onClick = { share(true) }) { Text("附加测算摘要") }
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LabeledChips(
    label: String,
    options: List<String>,
    selected: String?,
    onSelect: (String) -> Unit,
) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(4.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { o ->
            FilterChip(selected = selected == o, onClick = { onSelect(o) }, label = { Text(o) })
        }
    }
}

/** 四柱网格：一列一柱。triples = (天干, 地支, 十神)。 */
@Composable
fun PillarGrid(pillars: List<Triple<String, String, String>>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        listOf("年柱", "月柱", "日柱", "时柱").forEachIndexed { i, title ->
            val p = pillars.getOrNull(i)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(p?.first ?: "—", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
                        Text(p?.second ?: "—", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(p?.third ?: "—", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun KV(key: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(
            key,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(88.dp),
        )
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}

/**
 * 结论金句：结果页统一结构的第二层（PRD：排盘可视化 → 结论金句 → 分维度解读）。
 * 由本地引擎数据确定性推导的一句话结论，强调色呈现。
 */
@Composable
fun ResultHeadline(text: String) {
    Text(
        "结论",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
    )
    Spacer(Modifier.height(4.dp))
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(Modifier.height(10.dp))
}

/**
 * 人话层（双层输出铁律的专业侧）：排盘专业数据保可核，这句保可懂。
 * 由引擎确定性推导、不经 LLM，随排盘即时呈现。
 */
@Composable
fun PlainNote(text: String) {
    Text(
        "人话版：$text",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(10.dp))
}

@Composable
fun StaleResultNotice(visible: Boolean) {
    if (!visible) return
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.Info,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "输入已修改，下方仍是上次结果；重新计算后更新。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Spacer(Modifier.height(8.dp))
}

/** 圆形图标操作钮（44dp 触控 + 二字标签）：解读完成区的动作形态。 */
@Composable
fun ActionIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            onClick = onClick,
            modifier = Modifier.size(44.dp),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(icon, contentDescription = label, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------------------------------------------------------------------------
// 生日输入：日期选择器 + 阳历/农历双模式（PRD「阳历/农历生日」）
// ---------------------------------------------------------------------------

private val YMD_RE = Regex("""^\d{4}-\d{1,2}-\d{1,2}$""")

/** 解析 YYYY-MM-DD；空串或格式错返回 null（交由上层提示）。 */
fun parseYmdOrNull(s: String): LocalDate? {
    val t = s.trim()
    if (!YMD_RE.matches(t)) return null
    val p = t.split("-").map { it.toInt() }
    return runCatching { LocalDate.of(p[0], p[1], p[2]) }.getOrNull()
}

private val LUNAR_MONTH_LABELS = listOf(
    "正月", "二月", "三月", "四月", "五月", "六月",
    "七月", "八月", "九月", "十月", "十一月", "十二月",
)

/** 日期输入框：可手动输入，右侧日历图标唤起 Material3 选择器（不允许未来日期）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(value: String, onValueChange: (String) -> Unit) {
    var showPicker by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text("出生日期（阳历）") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        supportingText = { Text("格式 YYYY-MM-DD，或点右侧日历选择") },
        trailingIcon = {
            IconButton(onClick = { showPicker = true }) {
                Icon(Icons.Outlined.CalendarMonth, contentDescription = "打开日期选择器")
            }
        },
    )
    if (showPicker) {
        val initialMillis = parseYmdOrNull(value)?.toEpochDay()?.times(86400000L)
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis <= System.currentTimeMillis()
            },
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { ms ->
                        onValueChange(
                            Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString(),
                        )
                    }
                    showPicker = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("取消") } },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

/** 生日输入状态：阳历/农历双模式；resolve() 在提交时换算为公历日，失败抛可读异常。 */
class BirthInputState(initialSolar: String, initiallyTouched: Boolean = false) {
    var mode by mutableStateOf("solar")
    var solarDate by mutableStateOf(initialSolar)
    var lunarYear by mutableStateOf("")
    var lunarMonth by mutableStateOf(1)
    var lunarLeap by mutableStateOf(false)
    var lunarDay by mutableStateOf("")
    var touched by mutableStateOf(initiallyTouched)
        private set

    fun markTouched() {
        touched = true
    }

    fun resolve(): LocalDate {
        if (mode == "solar") {
            if (solarDate.isBlank()) throw IllegalArgumentException("请先选择出生日期")
            return parseYmdOrNull(solarDate)
                ?: throw IllegalArgumentException("日期格式应为 YYYY-MM-DD")
        }
        val y = lunarYear.trim().toIntOrNull() ?: throw IllegalArgumentException("请输入农历年份（如 1990）")
        val d = lunarDay.trim().toIntOrNull() ?: throw IllegalArgumentException("请输入农历日（初一记 1）")
        if (lunarLeap && BaziEngine.leapMonthOf(y) != lunarMonth) {
            val lm = BaziEngine.leapMonthOf(y)
            throw IllegalArgumentException(
                if (lm == 0) "$y 年没有闰月" else "$y 年的闰月是闰${LUNAR_MONTH_LABELS[lm - 1]}",
            )
        }
        return BaziEngine.lunarToSolar(y, lunarMonth, d, lunarLeap)
    }

    fun fingerprint(): String = runCatching { resolve().toString() }.getOrElse {
        listOf(mode, solarDate.trim(), lunarYear.trim(), lunarMonth, lunarLeap, lunarDay.trim())
            .joinToString("|")
    }

    /** 展示用摘要（阳历口径，用于历史记录与解读输入摘要）。 */
    fun summary(resolved: LocalDate): String =
        if (mode == "solar") resolved.toString()
        else "农历${lunarYear.trim()}年${if (lunarLeap) "闰" else ""}${LUNAR_MONTH_LABELS[lunarMonth - 1]}${lunarDay.trim()}日（阳历 $resolved）"
}

internal val BirthInputStateSaver = listSaver<BirthInputState, Any>(
    save = {
        listOf(it.mode, it.solarDate, it.lunarYear, it.lunarMonth, it.lunarLeap, it.lunarDay, it.touched)
    },
    restore = {
        BirthInputState("", it[6] as Boolean).apply {
            mode = it[0] as String
            solarDate = it[1] as String
            lunarYear = it[2] as String
            lunarMonth = it[3] as Int
            lunarLeap = it[4] as Boolean
            lunarDay = it[5] as String
        }
    },
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BirthInputField(title: String, state: BirthInputState) {
    Column {
        // 标题与模式切换分行：标题长时不再把农历 chip 挤出屏幕
        Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("solar" to "阳历", "lunar" to "农历").forEach { (v, name) ->
                FilterChip(selected = state.mode == v, onClick = { state.markTouched(); state.mode = v }, label = { Text(name) })
            }
        }
        Spacer(Modifier.height(8.dp))
        if (state.mode == "solar") {
            DateField(state.solarDate, onValueChange = { state.markTouched(); state.solarDate = it })
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.lunarYear,
                    onValueChange = { state.markTouched(); state.lunarYear = it },
                    label = { Text("农历年份（如 1990）") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = state.lunarDay,
                    onValueChange = { state.markTouched(); state.lunarDay = it },
                    label = { Text("农历日（初一记 1）") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                LUNAR_MONTH_LABELS.forEachIndexed { i, name ->
                    FilterChip(
                        selected = state.lunarMonth == i + 1,
                        onClick = { state.markTouched(); state.lunarMonth = i + 1 },
                        label = { Text(name) },
                    )
                }
                FilterChip(
                    selected = state.lunarLeap,
                    onClick = { state.markTouched(); state.lunarLeap = !state.lunarLeap },
                    label = { Text("闰月") },
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "勾选「闰月」表示生于闰${LUNAR_MONTH_LABELS[state.lunarMonth - 1]}；非闰月年份会被引擎提示。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
