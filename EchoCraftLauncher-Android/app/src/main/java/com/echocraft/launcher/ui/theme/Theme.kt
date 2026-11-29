package com.echocraft.launcher.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** EchoCraft 配色：深空底 + 薄荷绿主色，强调“回声/水晶”的视觉语言。 */
val EchoBg = Color(0xFF0B0E14)
val EchoBgElevated = Color(0xFF10151F)
val EchoSurface = Color(0xFF151B26)
val EchoSurfaceHigh = Color(0xFF1D2532)
val EchoStroke = Color(0xFF2A3446)
val EchoPrimary = Color(0xFF46E0B0)
val EchoPrimaryDeep = Color(0xFF15705A)
val EchoSecondary = Color(0xFF6AA6FF)
val EchoText = Color(0xFFE6EDF3)
val EchoTextDim = Color(0xFF8A97AB)
val EchoDanger = Color(0xFFFF6B6B)
val EchoWarn = Color(0xFFFFC46B)
val EchoPurple = Color(0xFFB18CFF)

private val EchoColorScheme = darkColorScheme(
    primary = EchoPrimary,
    onPrimary = Color(0xFF04231A),
    primaryContainer = EchoPrimaryDeep,
    onPrimaryContainer = Color(0xFFD6FFF2),
    secondary = EchoSecondary,
    onSecondary = Color(0xFF03142B),
    background = EchoBg,
    onBackground = EchoText,
    surface = EchoSurface,
    onSurface = EchoText,
    surfaceVariant = EchoSurfaceHigh,
    onSurfaceVariant = EchoTextDim,
    outline = EchoStroke,
    error = EchoDanger,
)

private val EchoTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.4.sp,
    ),
)

private val EchoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun EchoCraftTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EchoColorScheme,
        typography = EchoTypography,
        shapes = EchoShapes,
        content = content,
    )
}

/** 日志等宽文本样式。 */
val MonoLogStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = 11.sp,
    lineHeight = 16.sp,
    color = EchoTextDim,
)
