package com.kolesnikovprod.ksetaorch.ui.theme.design

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.kolesnikovprod.ksetaorch.R

object KsenaxFontFamily {
    /** Non-pixel family, opt-in for the isolated Download UI. @since 0.4 */
    val MANROPE = FontFamily(
        Font(R.font.manrope_regular, FontWeight.Normal),
        Font(R.font.manrope_medium, FontWeight.Medium),
        Font(R.font.manrope_semibold, FontWeight.SemiBold),
        Font(R.font.manrope_bold, FontWeight.Bold),
    )

    val LOGOS_AND_HEADLINES_JERSEY_10_REGULAR = FontFamily(Font(R.font.jersey10_regular))

    val TITLES_COMIC_SANS_PIXEL = FontFamily(Font(R.font.comic_sans_ms_pixel))

    val STANDALONE_DEPARTURE_MONO = FontFamily(Font(R.font.departure_mono))
    val SETTINGS_MINECRAFT = FontFamily(Font(R.font.minecraft))
    val EPILEPSY_SANS = FontFamily(Font(R.font.epilepsy_sans))
    val EPILEPSY_SANS_BOLD = FontFamily(Font(R.font.epilepsy_sans_bold))
}
