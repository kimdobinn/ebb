package dev.ebb.ui

import androidx.annotation.FontRes
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.minimo.launcher.R

enum class FontStyleGroup(val label: String) {
    Clean("Clean"), Serif("Serif"), Playful("Bold & playful"), Mono("Mono & pixel"),
    Hand("Handwritten"), Korean("한글")
}

/** A font that comes with ebb. [name] is what settings store, so never rename one. */
class EbbFont(val name: String, val group: FontStyleGroup, load: () -> FontFamily) {
    val family: FontFamily by lazy(load)
}

private val Weights = listOf(FontWeight.Normal, FontWeight.SemiBold, FontWeight.Bold)

/** One file with every weight in it. */
@OptIn(ExperimentalTextApi::class)
private fun variable(@FontRes file: Int) = FontFamily(
    Weights.map { weight ->
        Font(
            file, weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
        )
    }
)

private fun files(@FontRes regular: Int, @FontRes semiBold: Int, @FontRes bold: Int) = FontFamily(
    Font(regular, FontWeight.Normal), Font(semiBold, FontWeight.SemiBold), Font(bold, FontWeight.Bold)
)

/** A font with one weight; it is drawn heavier by the system where bold is asked for. */
private fun single(@FontRes file: Int) = FontFamily(Font(file, FontWeight.Normal))

val EbbFonts: List<EbbFont> = listOf(
    EbbFont("Inter", FontStyleGroup.Clean) {
        files(R.font.inter_regular, R.font.inter_semibold, R.font.inter_bold)
    },
    EbbFont("Lexend", FontStyleGroup.Clean) {
        files(R.font.lexend_regular, R.font.lexend_semibold, R.font.lexend_bold)
    },
    EbbFont("Nunito", FontStyleGroup.Clean) {
        files(R.font.nunito_regular, R.font.nunito_semibold, R.font.nunito_bold)
    },
    EbbFont("Outfit", FontStyleGroup.Clean) { variable(R.font.outfit) },
    EbbFont("Poppins", FontStyleGroup.Clean) {
        files(R.font.poppins_regular, R.font.poppins_semibold, R.font.poppins_bold)
    },
    EbbFont("Quicksand", FontStyleGroup.Clean) { variable(R.font.quicksand) },
    EbbFont("Space Grotesk", FontStyleGroup.Clean) { variable(R.font.space_grotesk) },
    EbbFont("Fraunces", FontStyleGroup.Serif) { variable(R.font.fraunces) },
    EbbFont("Instrument Serif", FontStyleGroup.Serif) { single(R.font.instrument_serif) },
    EbbFont("Playfair Display", FontStyleGroup.Serif) { variable(R.font.playfair_display) },
    EbbFont("Bebas Neue", FontStyleGroup.Playful) { single(R.font.bebas_neue) },
    EbbFont("DynaPuff", FontStyleGroup.Playful) {
        files(R.font.dynapuff_regular, R.font.dynapuff_semibold, R.font.dynapuff_bold)
    },
    EbbFont("Righteous", FontStyleGroup.Playful) { single(R.font.righteous) },
    EbbFont("Syne", FontStyleGroup.Playful) { variable(R.font.syne) },
    EbbFont("JetBrains Mono", FontStyleGroup.Mono) { variable(R.font.jetbrains_mono) },
    EbbFont("Pixelify Sans", FontStyleGroup.Mono) { variable(R.font.pixelify_sans) },
    EbbFont("Caveat", FontStyleGroup.Hand) { variable(R.font.caveat) },
    EbbFont("Do Hyeon", FontStyleGroup.Korean) { single(R.font.do_hyeon) },
    EbbFont("Gaegu", FontStyleGroup.Korean) { single(R.font.gaegu) },
    EbbFont("Gowun Batang", FontStyleGroup.Korean) { single(R.font.gowun_batang) },
    EbbFont("Gowun Dodum", FontStyleGroup.Korean) { single(R.font.gowun_dodum) }
)

private val FontsByName = EbbFonts.associateBy { it.name }

fun ebbFontFamily(name: String): FontFamily? = FontsByName[name]?.family
