package com.polauti.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object PolaUtiColors {
    val WarmLinen = Color(0xFFF6F2EB)
    val CardWhite = Color(0xFFFFFFFF)
    val SurfaceMuted = Color(0xFFFAF7F2)
    val SurfaceBar = Color(0xFFEFEAE0)
    val BorderWarm = Color(0xFFDDD5C7)
    val BorderStrong = Color(0xFFD4CBB9)
    val BotanicalGreen = Color(0xFF1F5E4B)
    val BotanicalGreenDark = Color(0xFF174B3B)
    val BotanicalGreenSoft = Color(0xFFEEF4F1)
    val BotanicalGreenBorder = Color(0xFFC7DBD2)
    val PrintSlate = Color(0xFF2C4F6B)
    val Terracotta = Color(0xFFB8502A)
    val TerracottaDark = Color(0xFF9C4220)
    val InkPrimary = Color(0xFF1C211E)
    val InkSecondary = Color(0xFF555E58)
    val FavoriteBg = Color(0xFFFFF4D6)
    val FavoriteBorder = Color(0xFFE6C56B)
    val FavoriteInk = Color(0xFFB87D0B)
    val DoneBg = Color(0xFFDDF0E7)
    val DoneBorder = Color(0xFF8AC4AA)
    val DoneInk = Color(0xFF185A43)
    val DangerBg = Color(0xFFFDF1EF)
    val DangerBorder = Color(0xFFE0B7B0)
    val DangerInk = Color(0xFF9E2F1E)
    val CropBackdrop = Color(0xFF252A27)
}

private val LightColorScheme = lightColorScheme(
    primary = PolaUtiColors.BotanicalGreen,
    onPrimary = Color.White,
    primaryContainer = PolaUtiColors.BotanicalGreenSoft,
    onPrimaryContainer = PolaUtiColors.BotanicalGreenDark,
    secondary = PolaUtiColors.PrintSlate,
    onSecondary = Color.White,
    tertiary = PolaUtiColors.Terracotta,
    onTertiary = Color.White,
    background = PolaUtiColors.WarmLinen,
    onBackground = PolaUtiColors.InkPrimary,
    surface = PolaUtiColors.CardWhite,
    onSurface = PolaUtiColors.InkPrimary,
    surfaceVariant = PolaUtiColors.SurfaceMuted,
    onSurfaceVariant = PolaUtiColors.InkSecondary,
    outline = PolaUtiColors.BorderStrong,
    outlineVariant = PolaUtiColors.BorderWarm,
    error = PolaUtiColors.DangerInk,
    onError = Color.White,
)

private val PolaUtiTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        color = PolaUtiColors.InkPrimary,
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold,
        color = PolaUtiColors.InkPrimary,
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Bold,
        color = PolaUtiColors.InkPrimary,
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
        color = PolaUtiColors.InkPrimary,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
        color = PolaUtiColors.InkSecondary,
    ),
    labelLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Bold,
        color = PolaUtiColors.InkPrimary,
    ),
    labelMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = PolaUtiColors.InkSecondary,
    ),
)

@Composable
fun PolaUtiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = PolaUtiTypography,
        content = content,
    )
}
