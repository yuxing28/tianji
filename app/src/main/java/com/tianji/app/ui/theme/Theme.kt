package com.tianji.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// 墨（深色）：近黑底 + 青玉点缀
val InkBackground = Color(0xFF0C0D0F)
val InkSurface = Color(0xFF16181B)
val InkSurface2 = Color(0xFF1E2126)
val InkForeground = Color(0xFFE8EAED)
val InkMuted = Color(0xFF9BA1A6)
val InkPrimary = Color(0xFF8FC7CC)
val InkOnPrimary = Color(0xFF0C0D0F)
val InkSecondary = Color(0xFF3A3D42)
val InkOutline = Color(0xFF232529)
val InkError = Color(0xFFE5695E)

private val InkColors = darkColorScheme(
    primary = InkPrimary,
    onPrimary = InkOnPrimary,
    primaryContainer = Color(0xFF1F3E42),
    onPrimaryContainer = Color(0xFFC9E9EC),
    secondary = InkSecondary,
    onSecondary = InkForeground,
    secondaryContainer = Color(0xFF232B2C),
    onSecondaryContainer = Color(0xFFC9E9EC),
    tertiaryContainer = Color(0xFF232B2C),
    onTertiaryContainer = Color(0xFFC9E9EC),
    background = InkBackground,
    onBackground = InkForeground,
    surface = InkSurface,
    onSurface = InkForeground,
    surfaceVariant = InkSurface2,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = Color(0xFF070809),
    surfaceContainerLow = Color(0xFF131518),
    surfaceContainer = Color(0xFF17191C),
    surfaceContainerHigh = Color(0xFF1E2126),
    surfaceContainerHighest = Color(0xFF25282C),
    outline = Color.White.copy(alpha = 0.10f),
    outlineVariant = Color.White.copy(alpha = 0.07f),
    error = InkError,
    onError = InkOnPrimary,
    inverseSurface = Color(0xFFE8EAED),
    inverseOnSurface = Color(0xFF16181B),
    inversePrimary = Color(0xFF2E6F76),
)

// 纸（浅色）：宣纸米白底 + 墨字 + 暖灰细线；同一青玉色。不跟随系统，默认墨色（移动端独立主题，T3 口径）
val PaperBackground = Color(0xFFF5F1E8)
val PaperSurface = Color(0xFFFDFBF5)
val PaperSurface2 = Color(0xFFEEE9DD)
val PaperForeground = Color(0xFF26282B)
val PaperMuted = Color(0xFF6B6E70)
val PaperPrimary = Color(0xFF2E6F76)
val PaperOnPrimary = Color(0xFFFFFFFF)
val PaperSecondary = Color(0xFFE2DCCE)
val PaperOutline = Color(0xFFD8D2C2)
val PaperError = Color(0xFFA93B2C)

private val PaperColors = lightColorScheme(
    primary = PaperPrimary,
    onPrimary = PaperOnPrimary,
    primaryContainer = Color(0xFFC4E4E7),
    onPrimaryContainer = Color(0xFF062F34),
    secondary = PaperSecondary,
    onSecondary = PaperForeground,
    secondaryContainer = Color(0xFFE7E2D5),
    onSecondaryContainer = Color(0xFF0E3236),
    tertiaryContainer = Color(0xFFE7E2D5),
    onTertiaryContainer = Color(0xFF0E3236),
    background = PaperBackground,
    onBackground = PaperForeground,
    surface = PaperSurface,
    onSurface = PaperForeground,
    surfaceVariant = PaperSurface2,
    onSurfaceVariant = PaperMuted,
    surfaceContainerLowest = Color(0xFFFFFEFA),
    surfaceContainerLow = Color(0xFFFAF7EF),
    surfaceContainer = Color(0xFFF6F2E9),
    surfaceContainerHigh = Color(0xFFF1ECE1),
    surfaceContainerHighest = Color(0xFFECE6D8),
    outline = PaperOutline,
    outlineVariant = PaperOutline,
    error = PaperError,
    onError = Color.White,
    inverseSurface = Color(0xFF2B2F30),
    inverseOnSurface = Color(0xFFF0F2F1),
    inversePrimary = Color(0xFF8FC7CC),
)

// 编辑式层级（craft/typography）：display 用衬线（宋体气质 = 墨的人格化）、
// 字重三档制（400 读 / 500 强调 / 600 宣告），层级靠尺度与留白不靠加粗。
private val TianjiTypography = Typography().run {
    copy(
        headlineMedium = TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Medium,
            fontSize = 28.sp,
            letterSpacing = 2.sp,
        ),
        headlineLarge = TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Medium,
            fontSize = 32.sp,
        ),
        titleLarge = TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Medium,
            fontSize = 22.sp,
        ),
        titleMedium = TextStyle(
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
        ),
        labelSmall = TextStyle(
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            letterSpacing = 0.4.sp,
        ),
    )
}

@Composable
fun TianjiTheme(
    themeMode: String = "system",
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val colorScheme = when {
        // Material You：Android 12+ 从壁纸提取动态配色
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        else -> if (dark) InkColors else PaperColors
    }
    // material3 1.4.0（当前 stable）中 MaterialExpressiveTheme / expressiveColorScheme
    // 仍为 internal（1.5.0 才公开）；组件内部已默认使用 1.4.0 新 MotionScheme 动效。
    MaterialTheme(
        colorScheme = colorScheme,
        typography = TianjiTypography,
        content = content,
    )
}
