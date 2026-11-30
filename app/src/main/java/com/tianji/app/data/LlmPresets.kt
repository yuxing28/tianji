package com.tianji.app.data

data class LlmPreset(
    val id: String,
    val name: String,
    val baseUrl: String,
    val model: String,
    val anthropic: Boolean = false,
)

/**
 * 预设口径对齐 ZCode 内置服务商矩阵（34 家，见 workbuddy-experts/ZCode-Mining）。
 * Anthropic 兼容端点的 baseUrl = 各家 ANTHROPIC_BASE_URL + "/v1"
 * （SDK 惯例是在 base 后拼 /v1/messages，本应用 LlmClient 拼 /messages）。
 */
val LLM_PRESETS = listOf(
    LlmPreset("xfyun", "讯飞星火", "https://maas-api.cn-huabei-1.xf-yun.com/v2", "spark-x2.6"),
    LlmPreset("deepseek", "DeepSeek", "https://api.deepseek.com/v1", "deepseek-chat"),
    LlmPreset("deepseek-anthro", "DeepSeek (Anthro)", "https://api.deepseek.com/anthropic/v1", "deepseek-chat", anthropic = true),
    LlmPreset("qwen", "通义千问", "https://dashscope.aliyuncs.com/compatible-mode/v1", "qwen-plus"),
    LlmPreset("kimi", "Kimi", "https://api.moonshot.cn/v1", "kimi-latest"),
    LlmPreset("kimi-anthro", "Kimi (Anthro)", "https://api.moonshot.cn/anthropic/v1", "kimi-k3.1-pro", anthropic = true),
    LlmPreset("zhipu", "智谱", "https://open.bigmodel.cn/api/paas/v4", "glm-4-flash"),
    LlmPreset("zhipu-anthro", "智谱 (Anthro)", "https://open.bigmodel.cn/api/anthropic/v1", "GLM-5.3", anthropic = true),
    LlmPreset("zai", "Z.ai（智谱国际）", "https://api.z.ai/api/paas/v4", "GLM-5.3"),
    LlmPreset("minimax-anthro", "MiniMax (Anthro)", "https://api.minimaxi.com/anthropic/v1", "MiniMax-M2.7", anthropic = true),
    LlmPreset("ark-anthro", "火山方舟·豆包 (Anthro)", "https://ark.cn-beijing.volces.com/api/compatible/v1", "doubao-seed-2-1-pro-260915", anthropic = true),
    LlmPreset("hunyuan", "腾讯混元", "https://tokenhub.tencentmaas.com/v1", "hy4-preview"),
    LlmPreset("siliconflow", "硅基流动", "https://api.siliconflow.cn/v1", "deepseek-ai/DeepSeek-V4-Flash"),
    // 天翼星辰（实测 2026-11-29：OpenAI 兼容，流式 reasoning_content 与本应用解析兼容；
    // Xing4.1 为重推理模型，推理消耗 token，OpenAI 路径不设 max_tokens 以免正文被挤空）
    LlmPreset("teleai", "天翼星辰", "https://api-maas.teleai.com.cn/v1", "Xing4.1-Preview"),
    LlmPreset("openrouter-anthro", "OpenRouter (Anthro)", "https://openrouter.ai/api/v1", "anthropic/claude-fable-5.1", anthropic = true),
    LlmPreset("openai", "OpenAI 兼容", "https://api.openai.com/v1", "gpt-5.6-terra"),
    LlmPreset("anthropic", "Anthropic", "https://api.anthropic.com/v1", "claude-sonnet-5-5", anthropic = true),
)
