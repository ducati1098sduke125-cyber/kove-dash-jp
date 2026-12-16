// Modified by k-tetsuhiro for kove-dash-jp (2026).
// v1.1 Smooth display fonts.
package com.kovedash.app.ui.theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import com.kovedash.app.R

object KoveFonts {

    private val provider = GoogleFont.Provider(
        providerAuthority = "com.google.android.gms.fonts",
        providerPackage = "com.google.android.gms",
        certificates = R.array.com_google_android_gms_fonts_certs,
    )

    val BungeeInline = FontFamily(
        Font(googleFont = GoogleFont("Bungee Inline"), fontProvider = provider),
    )

    val Bungee = FontFamily(
        Font(googleFont = GoogleFont("Bungee"), fontProvider = provider),
    )

    val BowlbyOne = FontFamily(
        Font(googleFont = GoogleFont("Bowlby One"), fontProvider = provider),
        Font(googleFont = GoogleFont("Bowlby One"), fontProvider = provider, style = FontStyle.Italic),
    )

    val PressStart2P = FontFamily.SansSerif

    val VT323 = FontFamily.SansSerif

    val BarlowCondensed = FontFamily(
        Font(googleFont = GoogleFont("Barlow Condensed"), fontProvider = provider, weight = FontWeight.Normal),
        Font(googleFont = GoogleFont("Barlow Condensed"), fontProvider = provider, weight = FontWeight.Bold),
        Font(googleFont = GoogleFont("Barlow Condensed"), fontProvider = provider, weight = FontWeight.Black),
    )

    val SairaStencilOne = FontFamily(
        Font(googleFont = GoogleFont("Saira Stencil One"), fontProvider = provider),
    )
}
