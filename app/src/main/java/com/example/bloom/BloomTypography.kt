package com.example.bloom

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/*
 * Police de l'app : DM Sans (licence libre SIL OFL, voir licenses/DMSans-OFL.txt).
 * Un seul fichier variable (res/font/dmsans.ttf) couvre toutes les graisses.
 * Pour changer de police : remplacer dmsans.ttf (et R.font.dmsans ci-dessous).
 */
@OptIn(ExperimentalTextApi::class)
private fun fontAt(weight: FontWeight) = Font(
    resId = R.font.dmsans,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
)

val BloomFontFamily = FontFamily(
    listOf(
        FontWeight.Light, FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold,
        FontWeight.Bold, FontWeight.ExtraBold, FontWeight.Black
    ).map { fontAt(it) }
)

/**
 * "tnum" = chiffres à largeur fixe, réservé aux chronos et minuteurs
 * pour qu'ils ne "tremblent" pas quand les chiffres changent.
 */
const val TIMER_FONT_FEATURES = "tnum"

/** Espacement des lettres remis à zéro : DM Sans est dessinée pour être lue sans espacement ajouté. */
private fun TextStyle.bloom() = copy(fontFamily = BloomFontFamily, letterSpacing = 0.sp)

val BloomTypography: Typography = Typography().let { t ->
    Typography(
        displayLarge = t.displayLarge.bloom(),
        displayMedium = t.displayMedium.bloom(),
        displaySmall = t.displaySmall.bloom(),
        headlineLarge = t.headlineLarge.bloom(),
        headlineMedium = t.headlineMedium.bloom(),
        headlineSmall = t.headlineSmall.bloom(),
        titleLarge = t.titleLarge.bloom(),
        titleMedium = t.titleMedium.bloom(),
        titleSmall = t.titleSmall.bloom(),
        bodyLarge = t.bodyLarge.bloom(),
        bodyMedium = t.bodyMedium.bloom(),
        bodySmall = t.bodySmall.bloom(),
        labelLarge = t.labelLarge.bloom(),
        labelMedium = t.labelMedium.bloom(),
        labelSmall = t.labelSmall.bloom()
    )
}

/** Style des chronos : police de l'app + chiffres à largeur fixe. */
val timerTextStyle: TextStyle
    @Composable get() = LocalTextStyle.current.copy(fontFeatureSettings = TIMER_FONT_FEATURES)
