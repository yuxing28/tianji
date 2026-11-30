# 天机 · 开发协作规范（AGENTS.md）

> 任何 AI / 开发者接手本仓库前必读。规则来源：design-system MASTER、「墨」token 体系，
> 以及 workbuddy-experts 逆向参考库的可执行纪律（anti-ai-slop / motion 五类路由 /
> state-coverage / 错误三分法 / 结论三档措辞）。**只学机制，不搬原文。**

## 1. 项目速览

- Android 原生，Kotlin 100%，Jetpack Compose + Material 3，单 Activity + Navigation Compose
- 架构铁律：**本地确定性引擎排盘，LLM 只做解读，绝不让 LLM 产出盘面数据**（"数据不可生图"同源原则——未来命盘图一律 Compose Canvas 由引擎数据绘制）
- 核心目录：`engine/`（六大确定性引擎：八字/紫微/姻缘/塔罗/风水/黄历）· `llm/`（双协议 SSE）· `data/`（DataStore）· `ui/`
- **紫微口径**（ZiweiEngine）：正月初一换年（农历年口径）、《全书》亮度表、魁钺 KY1、闰月 split（初一至十五归本月）、四化永远固定（年干）；金标准盘 = 2000-08-16 寅时 女（iztro 官方测试同源），改动安星逻辑必须先跑 `ZiweiEngineTest`
- **上游参考**：`docs/reference/_upstream/{iztro,ziwei-doushu}`（均 MIT，仅本地读，已 gitignore 不入库）；移植必须逐行核对公式并保留出处注释
- 参考资产库 `workbuddy-experts/`（已 gitignore，仅本地检索用，不入库不发布）

## 2. 设计 token（「墨」体系，禁硬编码色值）

任何 UI 代码禁止出现 `Color(0xFFxxxxxx)` 字面量，一切颜色走 `MaterialTheme.colorScheme` / `Theme.kt` 中的命名 token。

| 角色 | 暗色（墨） | 浅色（纸） | 用途 |
|---|---|---|---|
| background | `#0C0D0F` | `#F7F8F7` | 全局底 |
| surface | `#16181B` | `#FFFFFF` | 卡片 |
| surfaceVariant | `#1E2126` | `#EDF0F0` | 次级面板/输入框 |
| primary | `#8FC7CC` 雾青 | `#2E6F76` | 强调/选中/金句 |
| onPrimary | `#0C0D0F` | `#FFFFFF` | 主色上文字 |
| outline | `#232529` | `#D3D9DA` | 1px 细线 |

**禁**：渐变按钮、辉光、大面积彩色、第二强调色、emoji 当图标、书法体。字号层级：大标题 28 / 标题 20 / 正文 16 / 辅助 13（下限 11）。圆角：卡片 12–14，按钮 8，卦象格 8。

## 3. 动效纪律（motion 4/10）

- 动效只允许出现在五类状态变化：**进出 / 等待 / 直接操纵 / 连续性 / 状态反馈**；装饰性动效不进产品
- 数值：入场 240ms ease-out（FastOutSlowIn）+ 12dp 位移，错峰 60ms/项封顶 400ms；翻牌 550ms；退场 ≤ 入场一半
- **reduced-motion**：`ANIMATOR_DURATION_SCALE=0` 时一切动效直接渲染终态（`rememberReducedMotion()` 已实现，新动效必须接）
- 入场禁 ease-in，退场禁 ease-out，禁 t=0 起跳

## 4. 解读提示词铁律（改 `Common.kt` 的 BASE_STYLE / 各 moduleHint 前必读）

### 双层输出（产品铁律，先读这条）

**专业层保可核，人话层保可懂——两层必须同时在场：**
1. **屏幕静态层**：每张结果卡至少一句 `PlainNote("人话版：…")`，文案由引擎确定性推导（`ZiweiEngine.STAR_GLOSS` / `PALACE_GLOSS` / `juPlain`、八字十神与大运注解、风水三星图例），**不经 LLM、随排盘即时呈现**
2. **AI 解读层**：BASE_STYLE 已要求术语顺带解释 + 大白话总结；比喻一律现代生活（上班、存钱、搬家、感情），禁古风文白
3. 新模块/新卡片的验收标准：把结果页给不懂命理的人看 10 秒，能复述出"这页在讲什么"才算过；专业术语保留（可核），但每个术语第一次出现必须有它的"人话版"在场

1. **分段契约结构**：基调 / 硬规则 / 深度 / 输出 / 语言 / 安全 / 人味 —— 每段独立可测可替换，改动只动对应段
2. **禁编造必须是可判定条款**：「盘面没有的宫位、星曜、牌不写入解读」，不是"别瞎编"
3. **结论三档措辞**：盘面直接显示→「盘面显示」；综合推断→「综合来看偏向」；单一可能→「有一种解读是」；不把推测写成定论
4. **安全条款不可删**：自伤/轻生信号 → 放下玄学口吻 + 心理援助热线 12356，最后一行仍保留「以上解读仅供娱乐参考」
5. **凶象只提醒不恐吓**：禁"血光之灾"类词，不制造焦虑，不推销化解商品
6. **稳定前缀缓存亲和**：BASE_STYLE 永远在 system prompt 最前且不重排；易变内容（日期等）放消息尾部，不插进 system 稳定区
7. **引擎事实注入**：一律用 `<engine_facts>` 标签包裹（上下文卫生），不裸拼

## 5. 工程约定

- **错误按 kind 分类**：网络/超时/401·403/404/429/5xx/协议错各有专属文案，UI 一律消费 `LlmClient.friendlyError()`，禁止界面层自己解析异常字符串
- **重试双路**：网络/HTTP 错 → 重发同一请求（最多 1 次，且仅在未吐出任何正文时）；协议错（HTTP 200 但内容坏）→ 不重发，提示用户
- **流式中断**：已生成的半篇必须保留展示并标注"解读中断"，不整段丢弃（部分成功也是状态）
- **状态覆盖**：每个屏幕过一遍 加载/空/错误/部分成功/未配置 五态，缺态不许合并 PR
- **存储**：用户生辰、API Key、历史只进 DataStore 本机；任何新数据入口先问"这个字段离开设备会怎样"
- **输入记忆**：表单输入经 `InputMemoryStore` 按 key 存本机（`bazi.*` / `match.a.*` / `match.b.*` / `fengshui.*`）；回填模式 = 编辑态可空 state，null 表示"用户未动过"→ 已存值 → 默认占位，禁止用已存值覆盖用户正在编辑的内容
- **"每日"类内容禁用 random**：每日引句等必须按日期确定性选取（同日稳定、跨日轮换，见 `dailyPick`）
- **农历口径**：农历输入统一走 `BirthInputField`/`BirthInputState`，闰月开关用 `BaziEngine.leapMonthOf(year)` 校验；历史/解读摘要一律记阳历口径
- **真太阳时**：`BaziEngine.compute(longitude=...)` 按「钟点 + (经度−120)×4 + NOAA 均时差」校正，可跨日、可跨时辰（警告明示）；只选时辰时按时辰中点校正。公式移植自 `docs/reference/_upstream/ziwei-doushu`（MIT，NOAA solarcalc）；上游仓库含紫微斗数引擎与格局库，是 v0.3 紫微模块的移植源（仅本地参考，不入库）
- **生日输入**：新屏不许手写日期文本框，用共享的 `DateField`（Material3 选择器，禁止未来日期）或 `BirthInputField`（阳历/农历双模式）
- **版本**：`versionName` 跟 GitHub release tag 对齐（当前 0.2.0）；CI（.github/workflows/test.yml）在 push/PR 时跑引擎单测

## 6. 检索资产库（做新功能前先查）

`workbuddy-experts/README.md` 的「按需求找参考」表 + `asset-index.json`。高频条目：
- 服务商协议矩阵：`ZCode-Mining/assets/config/provider/zcode-builtin.json`（34 家，LlmPresets 口径来源）
- 去AI味：`Doubao-Mining/官方技能包/doubao-human-signal/`（禁用词库/情绪安全区）
- 金句公式：`Doubao-Mining/官方技能包/doubao-headlines-calendar/references/headline-methods.md`（情绪可推高、事实不能改写）
- 状态标记纯函数/Markdown 安全：`DSHSuperagent-Mining/assets/code/07-panel-and-client.md`
- 提示词分段与缓存：`Antigravity-Mining/assets/code/18-prompt-sections-and-cache.md`
- 历史水位裁剪：`ZCode-Mining/reports/kernel-src/compact/microcompact.ts`

## 7. 版权红线

参考库资产**只学框架、思想、机制——原文一个字不搬**。腾讯/字节/阿里的表达层有版权，模式与结构没有。对外产物（提示词、文案、设计）必须自己重写。
