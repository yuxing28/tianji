package com.tianji.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tianji.app.engine.ZiweiEngine

/**
 * 紫微经典四四盘：外十二宫（每宫：宫名 / 大限起岁 / 干支 / 主星亮度四化 / 吉煞杂曜），
 * 中宫四格放命盘信息（乾坤造 / 五行局 / 命主身主 / 命宫身宫干支）。
 * 布局：上排右起申未午巳，中两行辰卯｜酉戌，下排寅丑子亥（传统排盘方向）。
 */
@Composable
fun ZiweiGridCard(c: ZiweiEngine.ZiweiChart) {
    val byBase = c.palaces.associateBy { it.baseIdx }
    val grid = listOf(
        listOf(6, 5, 4, 3),      // 申 未 午 巳
        listOf(2, -1, -1, 7),    // 辰 中 | 酉
        listOf(1, -1, -1, 8),    // 卯 中 | 戌
        listOf(0, 11, 10, 9),    // 寅 丑 子 亥
    )
    val ming = c.palaceByName("命宫")!!
    val shen = c.palaces.first { it.isShenGong }
    SectionCard {
        Column {
            for ((ri, row) in grid.withIndex()) {
                Row(Modifier.fillMaxWidth()) {
                    for ((ci, cell) in row.withIndex()) {
                        when {
                            cell == -1 && ri == 1 && ci == 1 -> CenterInfo(c, ming, shen, Modifier.weight(2f).fillMaxHeight())
                            cell == -1 -> Spacer(Modifier.weight(1f).fillMaxHeight())
                            else -> byBase[cell]?.let { p ->
                                PalaceCell(p, Modifier.weight(1f).aspectRatio(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CenterInfo(c: ZiweiEngine.ZiweiChart, ming: ZiweiEngine.ZiweiPalace, shen: ZiweiEngine.ZiweiPalace, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(8.dp, 6.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text("${c.yearGanzhi}${c.sex}造", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(5.dp))
            Text(c.juText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(5.dp))
            Text("命主 ${c.mingZhu}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(8.dp, 6.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text("命宫 ${ming.ganzhi}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(5.dp))
            Text("身宫 ${shen.ganzhi}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(5.dp))
            Text("身主 ${c.shenZhu}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PalaceCell(p: ZiweiEngine.ZiweiPalace, modifier: Modifier) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (p.isShenGong) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (p.name == "命宫") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        ),
        modifier = modifier.padding(1.dp),
    ) {
        Column(Modifier.padding(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    p.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    "${p.daXianStart}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (p.isShenGong) {
                    Spacer(Modifier.width(3.dp))
                    Text("身", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
            Text(
                p.ganzhi,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val majors = p.stars.filter { it.type == "major" }
            if (majors.isEmpty() && p.borrowedStars.isNotEmpty()) {
                Text(
                    "借" + p.borrowedStars.joinToString("、"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            majors.forEach { s ->
                Text(
                    buildString {
                        append(s.name)
                        s.brightness?.let { append("($it)") }
                        s.siHua?.let { append("化$it") }
                    },
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val minors = p.stars.filter { it.type != "major" }
            if (minors.isNotEmpty()) {
                Text(
                    minors.joinToString(" ") { it.name + (it.siHua?.let { h -> "化$h" } ?: "") },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
