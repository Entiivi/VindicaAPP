package com.example.vindicaapp.ui.theme

import androidx.compose.material3.Typography as MaterialTypography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.vindicaapp.R

private val inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold)
)

private val material = MaterialTypography()

// Apply tabular digits to every role, including amounts embedded in descriptions.
private fun TextStyle.inInter(weight: FontWeight) = copy(
    fontFamily = inter,
    fontWeight = weight,
    fontFeatureSettings = "'tnum' 1"
)

val Typography = MaterialTypography(
    displayLarge = material.displayLarge.inInter(FontWeight.Bold),
    displayMedium = material.displayMedium.inInter(FontWeight.Bold),
    displaySmall = material.displaySmall.inInter(FontWeight.Bold),
    headlineLarge = material.headlineLarge.inInter(FontWeight.Bold),
    headlineMedium = material.headlineMedium.inInter(FontWeight.Bold),
    headlineSmall = material.headlineSmall.inInter(FontWeight.SemiBold),
    titleLarge = material.titleLarge.inInter(FontWeight.SemiBold),
    titleMedium = material.titleMedium.inInter(FontWeight.SemiBold),
    titleSmall = material.titleSmall.inInter(FontWeight.Medium),
    bodyLarge = material.bodyLarge.inInter(FontWeight.Normal),
    bodyMedium = material.bodyMedium.inInter(FontWeight.Normal),
    bodySmall = material.bodySmall.inInter(FontWeight.Normal),
    labelLarge = material.labelLarge.inInter(FontWeight.Medium),
    labelMedium = material.labelMedium.inInter(FontWeight.Medium),
    labelSmall = material.labelSmall.inInter(FontWeight.Medium)
)

internal val MaterialTypography.wordmark: TextStyle
    get() = titleLarge.copy(fontWeight = FontWeight.Medium, letterSpacing = 3.sp)

internal val MaterialTypography.amountLarge: TextStyle
    get() = headlineSmall.copy(fontWeight = FontWeight.Bold)

internal val MaterialTypography.amountMedium: TextStyle
    get() = titleMedium.copy(fontWeight = FontWeight.Bold)
