package com.tianji.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    val fontScale = LocalDensity.current.fontScale
    var selected by remember { mutableStateOf<ZiweiEngine.ZiweiPalace?>(null) }
    if (fontScale >= 1.3f) {
        ZiweiPalaceList(c) { selected = it }
    } else {
        val byBase = c.palaces.associateBy { it.baseIdx }
        val grid = listOf(
            listOf(6, 5, 4, 3),
            listOf(2, -1, -1, 7),
            listOf(1, -1, -1, 8),
            listOf(0, 11, 10, 9),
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
                                    PalaceCell(p, Modifier.weight(1f).aspectRatio(1f)) { selected = p }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    selected?.let { palace ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text("${palace.name} · ${palace.ganzhi}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("大限 ${palace.daXianStart} 岁起${if (palace.isShenGong) " · 身宫" else ""}")
                    Spacer(Modifier.height(8.dp))
                    palace.stars.forEach { star -> StarDetail(star) }
                    if (palace.stars.isEmpty()) {
                        Text("此宫无星曜", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (palace.borrowedStars.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text("借对宫：${palace.borrowedStars.joinToString("、")}")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selected = null }) { Text("知道了") } },
        )
    }
}

@Composable
private fun ZiweiPalaceList(c: ZiweiEngine.ZiweiChart, onPick: (ZiweiEngine.ZiweiPalace) -> Unit) {
    SectionCard {
        Column {
            Text("宫位明细", style = MaterialTheme.typography.titleSmall)
            Text(
                "大字号下已切换为列表，点宫位查看完整星曜。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            c.palaces.forEachIndexed { index, palace ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(
                    Modifier.fillMaxWidth().clickable { onPick(palace) }.padding(vertical = 10.dp)
                        .semantics(mergeDescendants = true) { contentDescription = palaceDescription(palace) },
                ) {
                    Text(
                        "${palace.name} · ${palace.ganzhi} · 大限 ${palace.daXianStart} 岁起",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (palace.name == "命宫") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        palace.stars.joinToString("、") { star ->
                            star.name + (star.brightness?.let { "($it)" } ?: "") +
                                (star.siHua?.let { "化$it" } ?: "")
                        }.ifEmpty { if (palace.borrowedStars.isEmpty()) "无星曜" else "借对宫：${palace.borrowedStars.joinToString("、")}" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun StarDetail(star: ZiweiEngine.ZiweiStar) {
    Text(
        star.name + (star.brightness?.let { " · $it" } ?: "") + (star.siHua?.let { " · 化$it" } ?: ""),
        style = MaterialTheme.typography.bodyMedium,
    )
}

private fun palaceDescription(p: ZiweiEngine.ZiweiPalace): String = buildString {
    append("${p.name}，${p.ganzhi}，大限${p.daXianStart}岁起")
    if (p.isShenGong) append("，身宫")
    if (p.stars.isNotEmpty()) {
        append("，星曜：")
        append(p.stars.joinToString("、") { star ->
            star.name + (star.brightness?.let { "($it)" } ?: "") + (star.siHua?.let { "化$it" } ?: "")
        })
    }
    if (p.borrowedStars.isNotEmpty()) append("，借对宫${p.borrowedStars.joinToString("、")}")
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
private fun PalaceCell(p: ZiweiEngine.ZiweiPalace, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (p.isShenGong) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (p.name == "命宫") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        ),
        modifier = modifier.padding(1.dp).clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = palaceDescription(p) },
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
