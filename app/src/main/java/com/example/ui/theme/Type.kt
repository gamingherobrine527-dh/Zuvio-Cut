package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val OutfitFontFamily = FontFamily(
    Font(R.font.outfit, FontWeight.Normal),
    Font(R.font.outfit, FontWeight.Medium),
    Font(R.font.outfit, FontWeight.SemiBold),
    Font(R.font.outfit, FontWeight.Bold)
)

val PlusJakartaFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

val BebasNeueFontFamily = FontFamily(
    Font(R.font.bebas_neue, FontWeight.Normal),
    Font(R.font.bebas_neue, FontWeight.Bold)
)

val PlayfairDisplayFontFamily = FontFamily(
    Font(R.font.playfair_display, FontWeight.Normal),
    Font(R.font.playfair_display, FontWeight.Bold)
)

val BodoniModaFontFamily = FontFamily(
    Font(R.font.bodoni_moda, FontWeight.Normal),
    Font(R.font.bodoni_moda, FontWeight.Bold)
)

val MontserratFontFamily = FontFamily(
    Font(R.font.montserrat, FontWeight.Normal),
    Font(R.font.montserrat, FontWeight.Medium),
    Font(R.font.montserrat, FontWeight.Bold)
)

val ArsenalFontFamily = FontFamily(
    Font(R.font.arsenal, FontWeight.Normal),
    Font(R.font.arsenal, FontWeight.Bold)
)

val RadleyFontFamily = FontFamily(
    Font(R.font.radley, FontWeight.Normal),
    Font(R.font.radley, FontWeight.Bold)
)

val HankenGroteskFontFamily = FontFamily(
    Font(R.font.hanken_grotesk, FontWeight.Normal),
    Font(R.font.hanken_grotesk, FontWeight.Medium),
    Font(R.font.hanken_grotesk, FontWeight.Bold)
)

val InterFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.Bold)
)

val PoppinsFontFamily = FontFamily(
    Font(R.font.poppins, FontWeight.Normal),
    Font(R.font.poppins, FontWeight.Medium),
    Font(R.font.poppins, FontWeight.Bold)
)

val BarlowFontFamily = FontFamily(
    Font(R.font.barlow, FontWeight.Normal),
    Font(R.font.barlow, FontWeight.Medium),
    Font(R.font.barlow, FontWeight.Bold)
)

val SpaceGroteskFontFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.Bold)
)

val SyneFontFamily = FontFamily(
    Font(R.font.syne, FontWeight.Normal),
    Font(R.font.syne, FontWeight.Bold)
)

val AntonFontFamily = FontFamily(
    Font(R.font.anton, FontWeight.Normal)
)

fun photoFontResId(fontId: String): Int = when (fontId) {
    "bodoni_moda" -> R.font.bodoni_moda
    "montserrat" -> R.font.montserrat
    "arsenal" -> R.font.arsenal
    "radley" -> R.font.radley
    "hanken_grotesk" -> R.font.hanken_grotesk
    "playfair_display" -> R.font.playfair_display
    "inter" -> R.font.inter
    "poppins" -> R.font.poppins
    "barlow" -> R.font.barlow
    "space_grotesk" -> R.font.space_grotesk
    "syne" -> R.font.syne
    "outfit" -> R.font.outfit
    "plus_jakarta_sans" -> R.font.plus_jakarta_sans
    "bebas_neue" -> R.font.bebas_neue
    "anton" -> R.font.anton
    "jetbrains_mono" -> R.font.jetbrains_mono
    else -> R.font.plus_jakarta_sans
}

fun photoFontFamily(fontId: String): FontFamily = when (fontId) {
    "bodoni_moda" -> BodoniModaFontFamily
    "montserrat" -> MontserratFontFamily
    "arsenal" -> ArsenalFontFamily
    "radley" -> RadleyFontFamily
    "hanken_grotesk" -> HankenGroteskFontFamily
    "playfair_display" -> PlayfairDisplayFontFamily
    "inter" -> InterFontFamily
    "poppins" -> PoppinsFontFamily
    "barlow" -> BarlowFontFamily
    "space_grotesk" -> SpaceGroteskFontFamily
    "syne" -> SyneFontFamily
    "outfit" -> OutfitFontFamily
    "bebas_neue" -> BebasNeueFontFamily
    "anton" -> AntonFontFamily
    "jetbrains_mono" -> JetBrainsMonoFontFamily
    else -> PlusJakartaFontFamily
}

fun photoNativeTypeface(
    context: android.content.Context,
    fontId: String,
    bold: Boolean,
    italic: Boolean
): android.graphics.Typeface {
    val base = runCatching {
        androidx.core.content.res.ResourcesCompat.getFont(context, photoFontResId(fontId))
    }.getOrNull() ?: android.graphics.Typeface.SANS_SERIF
    val style = when {
        bold && italic -> android.graphics.Typeface.BOLD_ITALIC
        bold -> android.graphics.Typeface.BOLD
        italic -> android.graphics.Typeface.ITALIC
        else -> android.graphics.Typeface.NORMAL
    }
    return android.graphics.Typeface.create(base, style)
}

val TimecodeTextStyle = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    fontFeatureSettings = "tnum"
)

val Typography = Typography(
    displaySmall = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 15.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 12.sp
    )
)
