package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.example.R

val EditorialSerifFamily = FontFamily(
    Font(R.font.playfair_display, FontWeight.Normal),
    Font(R.font.playfair_display, FontWeight.Medium),
    Font(R.font.playfair_display, FontWeight.SemiBold),
    Font(R.font.playfair_display, FontWeight.Bold)
)

val EditorialSansFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

private fun Float.scaledSp(scale: ReadingScale): TextUnit = (this * scale.multiplier).sp

fun buildEditorialTypography(scale: ReadingScale = ReadingScale.STANDARD): Typography {
    return Typography(
        displaySmall = TextStyle(
            fontFamily = EditorialSerifFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 32f.scaledSp(scale),
            lineHeight = 39f.scaledSp(scale),
            letterSpacing = (-0.25).sp
        ),
        headlineLarge = TextStyle(
            fontFamily = EditorialSerifFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 28f.scaledSp(scale),
            lineHeight = 35f.scaledSp(scale),
            letterSpacing = (-0.15).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = EditorialSerifFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 24f.scaledSp(scale),
            lineHeight = 31f.scaledSp(scale)
        ),
        headlineSmall = TextStyle(
            fontFamily = EditorialSerifFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20f.scaledSp(scale),
            lineHeight = 27f.scaledSp(scale)
        ),
        titleLarge = TextStyle(
            fontFamily = EditorialSerifFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 19f.scaledSp(scale),
            lineHeight = 26f.scaledSp(scale)
        ),
        titleMedium = TextStyle(
            fontFamily = EditorialSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16f.scaledSp(scale),
            lineHeight = 23f.scaledSp(scale),
            letterSpacing = 0.1.sp
        ),
        titleSmall = TextStyle(
            fontFamily = EditorialSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14f.scaledSp(scale),
            lineHeight = 20f.scaledSp(scale),
            letterSpacing = 0.1.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = EditorialSansFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 16f.scaledSp(scale),
            lineHeight = 26f.scaledSp(scale),
            letterSpacing = 0.15.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = EditorialSansFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.5f.scaledSp(scale),
            lineHeight = 22f.scaledSp(scale),
            letterSpacing = 0.15.sp
        ),
        bodySmall = TextStyle(
            fontFamily = EditorialSansFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.5f.scaledSp(scale),
            lineHeight = 18f.scaledSp(scale),
            letterSpacing = 0.2.sp
        ),
        labelLarge = TextStyle(
            fontFamily = EditorialSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14f.scaledSp(scale),
            lineHeight = 20f.scaledSp(scale),
            letterSpacing = 0.1.sp
        ),
        labelMedium = TextStyle(
            fontFamily = EditorialSansFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.5f.scaledSp(scale),
            lineHeight = 17f.scaledSp(scale),
            letterSpacing = 0.35.sp
        ),
        labelSmall = TextStyle(
            fontFamily = EditorialSansFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.5f.scaledSp(scale),
            lineHeight = 15f.scaledSp(scale),
            letterSpacing = 0.45.sp
        )
    )
}

val KlarDokumentTypography: Typography = buildEditorialTypography(ReadingScale.STANDARD)
