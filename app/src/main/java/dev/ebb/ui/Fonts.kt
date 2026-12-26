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

/** One file with every weight in it. Some look better drawn lighter or heavier than is asked for. */
@OptIn(ExperimentalTextApi::class)
private fun variable(
    @FontRes file: Int, normal: Int = 400, semiBold: Int = 600, bold: Int = 700
) = FontFamily(
    listOf(
        FontWeight.Normal to normal, FontWeight.SemiBold to semiBold, FontWeight.Bold to bold
    ).map { (weight, drawn) ->
        Font(file, weight, variationSettings = FontVariation.Settings(FontVariation.weight(drawn)))
    }
)

private fun files(@FontRes regular: Int, @FontRes semiBold: Int, @FontRes bold: Int) = FontFamily(
    Font(regular, FontWeight.Normal), Font(semiBold, FontWeight.SemiBold), Font(bold, FontWeight.Bold)
)

/** A font with one weight; it is drawn heavier by the system where bold is asked for. */
private fun single(@FontRes file: Int) = FontFamily(Font(file, FontWeight.Normal))

/** One weight that is heavy enough as it is, so bold looks the same. */
private fun heavy(@FontRes file: Int) = files(file, file, file)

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
    EbbFont("Manrope", FontStyleGroup.Clean) { variable(R.font.manrope) },
    EbbFont("Bricolage Grotesque", FontStyleGroup.Clean) { variable(R.font.bricolage_grotesque) },
    EbbFont("Familjen Grotesk", FontStyleGroup.Clean) { variable(R.font.familjen_grotesk) },
    EbbFont("Fraunces", FontStyleGroup.Serif) { variable(R.font.fraunces) },
    EbbFont("Instrument Serif", FontStyleGroup.Serif) { single(R.font.instrument_serif) },
    EbbFont("Playfair Display", FontStyleGroup.Serif) { variable(R.font.playfair_display) },
    EbbFont("Newsreader", FontStyleGroup.Serif) { variable(R.font.newsreader, bold = 600) },
    EbbFont("Cormorant Garamond", FontStyleGroup.Serif) {
        variable(R.font.cormorant_garamond, normal = 500, bold = 600)
    },
    EbbFont("Gloock", FontStyleGroup.Serif) { heavy(R.font.gloock) },
    EbbFont("Barlow Condensed", FontStyleGroup.Playful) {
        files(
            R.font.barlow_condensed_regular, R.font.barlow_condensed_semibold,
            R.font.barlow_condensed_semibold
        )
    },
    EbbFont("Big Shoulders Display", FontStyleGroup.Playful) {
        variable(R.font.big_shoulders_display, normal = 500, semiBold = 700, bold = 800)
    },
    EbbFont("Unbounded", FontStyleGroup.Playful) {
        variable(R.font.unbounded, normal = 300, semiBold = 500, bold = 500)
    },
    EbbFont("Bebas Neue", FontStyleGroup.Playful) { single(R.font.bebas_neue) },
    EbbFont("DynaPuff", FontStyleGroup.Playful) {
        files(R.font.dynapuff_regular, R.font.dynapuff_semibold, R.font.dynapuff_bold)
    },
    EbbFont("Righteous", FontStyleGroup.Playful) { single(R.font.righteous) },
    EbbFont("Syne", FontStyleGroup.Playful) { variable(R.font.syne) },
    EbbFont("JetBrains Mono", FontStyleGroup.Mono) { variable(R.font.jetbrains_mono) },
    EbbFont("Pixelify Sans", FontStyleGroup.Mono) { variable(R.font.pixelify_sans) },
    EbbFont("DM Mono", FontStyleGroup.Mono) {
        files(R.font.dm_mono_regular, R.font.dm_mono_medium, R.font.dm_mono_medium)
    },
    EbbFont("Doto", FontStyleGroup.Mono) {
        variable(R.font.doto, normal = 800, semiBold = 900, bold = 900)
    },
    EbbFont("Caveat", FontStyleGroup.Hand) { variable(R.font.caveat) },
    EbbFont("Do Hyeon", FontStyleGroup.Korean) { single(R.font.do_hyeon) },
    EbbFont("Gaegu", FontStyleGroup.Korean) { single(R.font.gaegu) },
    EbbFont("Gowun Batang", FontStyleGroup.Korean) { single(R.font.gowun_batang) },
    EbbFont("Gowun Dodum", FontStyleGroup.Korean) { single(R.font.gowun_dodum) },
    EbbFont("IBM Plex Sans KR", FontStyleGroup.Korean) {
        files(
            R.font.ibm_plex_sans_kr_regular, R.font.ibm_plex_sans_kr_semibold,
            R.font.ibm_plex_sans_kr_semibold
        )
    },
    EbbFont("Hahmlet", FontStyleGroup.Korean) { variable(R.font.hahmlet, bold = 600) },
    EbbFont("Song Myung", FontStyleGroup.Korean) { heavy(R.font.song_myung) }
)

private val FontsByName = EbbFonts.associateBy { it.name }

fun ebbFontFamily(name: String): FontFamily? = FontsByName[name]?.family
