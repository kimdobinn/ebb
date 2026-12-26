package dev.ebb.home

/** Where the clock and the apps are on Home. Stored by name, so never rename entries. */
enum class HomeLayout(val label: String) {
    /** The clock on top, the apps in the middle of what is left. */
    Classic("Classic"),

    /** A larger clock on top, the apps at the bottom, under the thumb. */
    Bottom("Bottom"),

    /** The hour over the minutes, as wide as fits, and the apps at the bottom. */
    Stacked("Stacked Clock");

    /** How much larger than the chosen size the clock is. */
    val clockScale: Float
        get() = when (this) {
            Classic -> 1f
            Bottom -> 1.18f
            Stacked -> 2.16f
        }

    /** How much of the empty space around the clock and between the apps is left. */
    val spacing: Float get() = if (this == Stacked) 0.5f else 1f

    /** How visible the date is, below a clock that stands out more. */
    val dateAlpha: Float get() = if (this == Classic) 1f else 0.65f
}
