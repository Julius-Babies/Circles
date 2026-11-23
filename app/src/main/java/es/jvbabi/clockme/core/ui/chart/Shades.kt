package es.jvbabi.clockme.core.ui.chart

/** How far the last part of a broken-up slice is lightened toward white. */
private const val LIGHTEST_SHADE = 0.6f

/**
 * How far toward white the [index]th of [count] parts of a slice is lightened: the first keeps
 * the slice's color, each later one is a bit lighter.
 */
fun shadeFraction(index: Int, count: Int): Float = if (count <= 1) 0f else LIGHTEST_SHADE * index / (count - 1)
