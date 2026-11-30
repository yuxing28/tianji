package com.tianji.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tianji.app.engine.BaziEngine

// 五行条配色（语义 muted 色板，效果层 <1% 预算）
private val WUXING_COLOR = mapOf(
    "木" to Color(0xFF5B8A72),
    "火" to Color(0xFFB0563E),
    "土" to Color(0xFFA98B5D),
    "金" to Color(0xFF8C8C96),
    "水" to Color(0xFF54708C),
)
private val SEAL_RED = Color(0xFFA63A2E)

/** 朱砂印：品牌锚点，效果层——一张卡最多一枚。 */
@Composable
fun SealMark(size: Int = 34) {
    Box(
        Modifier
            .size(size.dp)
            .rotate(-2f)
            .clip(RoundedCornerShape(6.dp))
            .background(SEAL_RED),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "天机",
            color = Color.White,
            fontSize = (size * 0.32).sp,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Medium,
            lineHeight = (size * 0.34).sp,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * 命纸卡：八字结果的 Hero 工牌（miora「命主工牌」+ 日签骨架的合体）。
 * 朱砂印 + 衬线四柱大字 + 五行占比条 + 双日期收底——可截图传播的第一张牌。
 */
@Composable
fun BaziPaperCard(r: BaziEngine.BaziResult) {
    SectionCard {
        // 印 + 标 + 农历
        Row(verticalAlignment = Alignment.CenterVertically) {
            SealMark()
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "命纸",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 2.4.sp,
                )
                Text(
                    r.solarText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                )
            }
            Text(
                r.lunarText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(14.dp))

        // 四柱大字（衬线 = 墨）
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf(
                Triple("年柱", r.yearPillar, r.yearPillar.shishen),
                Triple("月柱", r.monthPillar, r.monthPillar.shishen),
                Triple("日柱", r.dayPillar, "日主"),
                Triple("时柱", r.hourPillar, r.hourPillar.shishen),
            ).forEach { (label, p, shishen) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    val ganKnown = p.gan != "未知"
                    Text(
                        p.gan,
                        fontSize = 32.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Medium,
                        color = if (ganKnown) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    )
                    Text(
                        p.zhi,
                        fontSize = 32.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Medium,
                        color = if (ganKnown) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(shishen, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        // 五行占比条（数量口径，直接来自引擎 wuxingStats）
        val (counts, _) = BaziEngine.wuxingStats(r)
        val maxCount = counts.values.maxOrNull()?.coerceAtLeast(1) ?: 1
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            for (wx in listOf("木", "火", "土", "金", "水")) {
                val n = counts[wx] ?: 0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        wx,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(18.dp),
                    )
                    Box(
                        Modifier
                            .weight(1f)
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(n / maxCount.toFloat())
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(WUXING_COLOR[wx] ?: MaterialTheme.colorScheme.primary),
                        )
                    }
                    Text(
                        "$n",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(16.dp),
                        textAlign = TextAlign.End,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))
        Text(
            "${BaziEngine.dayElementOf(r)}命 · 生于${r.monthPillar.zhi}月（${r.jieName}后） · " +
                "${if (r.forward) "大运顺排" else "大运逆排"}起运${r.qiyunText} · 时辰${r.shichenText}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
