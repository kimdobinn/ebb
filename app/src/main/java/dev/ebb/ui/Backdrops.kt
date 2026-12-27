package dev.ebb.ui

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * The picture behind a theme. Each is drawn once, never animated, from shapes sized by the screen's
 * width, so the small preview in the theme picker is the same picture. They stay faint where text
 * goes: every line of text must read as well as on the plain colour.
 */
enum class Backdrop(internal val paint: DrawScope.() -> Unit) {
    Aurora({
        glow(0.15f, 0.16f, 0.75f, Color(0xFF1FD6A0), 0.34f)
        glow(0.70f, 0.24f, 0.60f, Color(0xFF1E9FC4), 0.30f)
        glow(1.00f, 0.06f, 0.65f, Color(0xFF8A5CF0), 0.38f)
        glow(0.40f, 1.02f, 0.70f, Color(0xFF0E5E63), 0.35f)
        stars(seed = 4, count = 46, color = Color.White, upTo = 0.75f)
    }),

    GoldenHour({
        vertical(listOf(Color(0xFF251A3A), Color(0xFF6B3350), Color(0xFFA64C36)))
        glow(0.72f, 0.80f, 0.80f, Color(0xFFFFB65C), 0.26f)
        drawCircle(Color(0xFFFFD08A), 46 * u, at(0.72f, 0.80f), alpha = 0.22f)
        // The sea in front of the sun.
        val horizon = size.height * 0.82f
        drawRect(Color(0xFF7E3638), Offset(0f, horizon), Size(size.width, size.height - horizon), alpha = 0.55f)
        repeat(9) { i ->
            val width = (120 - i * 9) * u
            val y = horizon + (10 + i * 13) * u
            line(0.72f * size.width - width / 2, y, 0.72f * size.width + width / 2, y, Color(0xFFFFC27A), 2f, 0.22f)
        }
    }),

    Synthwave({
        vertical(listOf(Color(0xFF150826), Color(0xFF2C0F4A), Color(0xFF4A1259)))
        val horizon = size.height * 0.80f
        val sun = Offset(size.width * 0.74f, horizon - 34 * u)
        clipRect(bottom = horizon) {
            drawCircle(
                Brush.verticalGradient(
                    listOf(Color(0xFFFFC65C), Color(0xFFFF4FA3)), sun.y - 70 * u, sun.y + 70 * u
                ), 70 * u, sun, alpha = 0.40f
            )
            repeat(5) { i ->
                val y = sun.y + (2 + i * 13) * u
                drawRect(Color(0xFF3F1156), Offset(sun.x - 72 * u, y), Size(144 * u, (2 + i) * u))
            }
        }
        val grid = Color(0xFFFF5FCF)
        repeat(8) { i ->
            val y = horizon + (size.height - horizon) * (i / 7f) * (i / 7f)
            line(0f, y, size.width, y, grid, 1.2f, 0.42f)
        }
        for (i in -14..14) {
            line(size.width / 2 + i * 16 * u, horizon, size.width / 2 + i * 74 * u, size.height, grid, 1.2f, 0.30f)
        }
    }),

    Blueprint({
        val ink = Color(0xFFBFD9FF)
        grid(20 * u, ink, 0.7f, 0.07f)
        grid(100 * u, ink, 1f, 0.14f)
        val c = at(0.78f, 0.80f)
        listOf(34f, 62f, 96f).forEach { circle(c, it, ink, 1.2f, 0.30f) }
        line(c.x - 116 * u, c.y, c.x + 116 * u, c.y, ink, 1f, 0.30f)
        line(c.x, c.y - 116 * u, c.x, c.y + 116 * u, ink, 1f, 0.30f)
        line(c.x, c.y, c.x + 68 * u, c.y - 68 * u, ink, 1f, 0.30f)
        val frame = 14 * u
        drawRect(ink, Offset(frame, frame), Size(size.width - 2 * frame, size.height - 2 * frame), 0.22f, Stroke(1 * u))
    }),

    Notebook({
        var y = 58 * u
        while (y < size.height) {
            line(0f, y, size.width, y, Color(0xFF6F93C7), 1f, 0.26f)
            y += 29 * u
        }
        line(34 * u, 0f, 34 * u, size.height, Color(0xFFD6455D), 1.4f, 0.38f)
    }),

    Terminal({
        glow(0.5f, 0.42f, 1.1f, Color(0xFF0E5C2C), 0.34f)
        var y = 0f
        while (y < size.height) {
            line(0f, y, size.width, y, Color.Black, 1.4f, 0.28f)
            y += 4 * u
        }
    }),

    DeepSea({
        vertical(listOf(Color(0xFF0D566E), Color(0xFF073248), Color(0xFF03121C)))
        listOf(0.05f to 0.10f, 0.30f to 0.13f, 0.62f to 0.09f, 0.85f to 0.12f).forEach { (x, width) ->
            val ray = Path().apply {
                moveTo(size.width * x, 0f)
                lineTo(size.width * (x + width), 0f)
                lineTo(size.width * (x + width - 0.22f), size.height * 0.62f)
                lineTo(size.width * (x - 0.42f), size.height * 0.62f)
                close()
            }
            drawPath(
                ray, Brush.verticalGradient(
                    listOf(Color(0x30C9FBFF), Color.Transparent), 0f, size.height * 0.62f
                )
            )
        }
        val random = Random(8)
        repeat(20) {
            val center = Offset(
                size.width * (0.62f + random.nextFloat() * 0.34f),
                size.height * (0.30f + random.nextFloat() * 0.68f)
            )
            circle(center, 2 + random.nextFloat() * 8, Color(0xFFBFF6FF), 1f, 0.30f)
        }
    }),

    Stargazer({
        vertical(listOf(Color(0xFF04050D), Color(0xFF0A0D22), Color(0xFF141736)))
        stars(seed = 21, count = 130, color = Color.White, upTo = 1f)
        // The Big Dipper.
        val dipper = listOf(
            0.50f to 0.835f, 0.60f to 0.800f, 0.68f to 0.815f, 0.76f to 0.832f,
            0.78f to 0.875f, 0.92f to 0.872f, 0.93f to 0.820f
        ).map { (x, y) -> at(x, y) }
        val gold = Color(0xFFF6D365)
        dipper.zipWithNext { a, b -> line(a.x, a.y, b.x, b.y, gold, 0.9f, 0.32f) }
        line(dipper[6].x, dipper[6].y, dipper[3].x, dipper[3].y, gold, 0.9f, 0.32f)
        dipper.forEach { drawCircle(gold, 2.3f * u, it, alpha = 0.9f) }
        val moon = at(0.86f, 0.085f)
        drawPath(crescent(moon, 20 * u), Color(0xFFFFF1C4), alpha = 0.85f)
    }),

    Eclipse({
        val c = at(0.90f, 0.84f)
        drawCircle(
            Brush.radialGradient(
                0f to Color.Transparent, 0.42f to Color.Transparent, 0.45f to Color(0xCCFFB36B),
                0.55f to Color(0x55E2683C), 1f to Color.Transparent,
                center = c, radius = 190 * u
            ), 190 * u, c
        )
        glow(0.75f, 0.84f - 60 * u / size.height, 0.13f, Color.White, 0.8f)
        drawCircle(Color(0xFF050404), 82 * u, c)
        circle(c, 82f, Color(0xFFFFE3BF), 1.6f, 0.9f)
        drawCircle(Color.White, 5 * u, Offset(c.x - 58 * u, c.y - 58 * u), alpha = 0.95f)
    }),

    Hanji({
        val random = Random(12)
        repeat(110) {
            val start = Offset(size.width * random.nextFloat(), size.height * random.nextFloat())
            val angle = random.nextFloat() * 2 * PI.toFloat()
            val length = (16 + random.nextFloat() * 50) * u
            val fiber = Path().apply {
                moveTo(start.x, start.y)
                quadraticTo(
                    start.x + cos(angle) * length * 0.6f + 8 * u, start.y + sin(angle) * length * 0.3f,
                    start.x + cos(angle) * length, start.y + sin(angle) * length
                )
            }
            drawPath(fiber, Color(0xFF8A6E48), 0.05f + random.nextFloat() * 0.13f, Stroke(0.9f * u))
        }
        // A seal with 물결 (ebb) in simple strokes.
        val side = 40 * u
        val corner = Offset(size.width - side - 26 * u, size.height * 0.88f)
        drawRoundRect(
            Color(0xFFBB3A2B), corner, Size(side, side),
            CornerRadius(5 * u), alpha = 0.85f
        )
        repeat(3) { i ->
            val y = corner.y + (11 + i * 9) * u
            val wave = Path().apply {
                moveTo(corner.x + 7 * u, y)
                quadraticTo(corner.x + 13.5f * u, y - 7 * u, corner.x + 20 * u, y)
                quadraticTo(corner.x + 26.5f * u, y + 7 * u, corner.x + 33 * u, y)
            }
            drawPath(wave, Color(0xFFF2EADB), style = Stroke(2.4f * u, cap = StrokeCap.Round))
        }
    }),

    Contours({
        contour(at(0.84f, 0.76f), 9, 20f, seed = 3)
        contour(at(0.08f, 0.20f), 8, 24f, seed = 9)
        contour(at(0.92f, 0.10f), 4, 20f, seed = 5)
    }),

    Riso({
        halftone(at(0.86f, 0.15f), 104f, Color(0xFFFF6A8B), 0.42f)
        drawCircle(Color(0xFF3FA7D6), 92 * u, at(0.90f, 0.84f), alpha = 0.26f)
        drawCircle(Color(0xFFFF6A8B), 74 * u, at(0.66f, 0.92f), alpha = 0.26f)
        drawCircle(Color(0xFFFFC93C), 40 * u, at(0.08f, 0.60f), alpha = 0.30f)
        halftone(at(0.10f, 0.95f), 70f, Color(0xFF3FA7D6), 0.36f)
    }),

    Bauhaus({
        val yellow = Color(0xFFF2B632)
        val red = Color(0xFFD8402F)
        val blue = Color(0xFF2B5DA8)
        val w = size.width
        val h = size.height
        drawArc(yellow, 90f, 90f, true, Offset(w - 100 * u, -100 * u), Size(200 * u, 200 * u))
        drawRect(red, Offset(w - 22 * u, h * 0.30f), Size(22 * u, 96 * u))
        circle(Offset(w - 58 * u, h - 74 * u), 78f, blue, 20f, 0.92f)
        drawCircle(red, 20 * u, Offset(w - 58 * u, h - 74 * u))
        drawRect(yellow, Offset(0f, h - 16 * u), Size(w * 0.52f, 16 * u))
        repeat(4) { line(0f, h * 0.52f + it * 9 * u, 16 * u, h * 0.52f + it * 9 * u, Color(0xFF1D1D1B), 3f, 1f) }
    }),

    Blossom({
        vertical(listOf(Color(0xFFFFF6F8), Color(0xFFFCE4EB), Color(0xFFF8D3DE)))
        val random = Random(17)
        repeat(34) {
            val center = Offset(size.width * random.nextFloat(), size.height * random.nextFloat())
            val length = (7 + random.nextFloat() * 9) * u
            rotate(random.nextFloat() * 360f, center) {
                val petal = Path().apply {
                    moveTo(center.x, center.y + length)
                    cubicTo(
                        center.x - length, center.y, center.x - length * 0.5f, center.y - length,
                        center.x, center.y - length * 0.6f
                    )
                    cubicTo(
                        center.x + length * 0.5f, center.y - length, center.x + length, center.y,
                        center.x, center.y + length
                    )
                }
                drawPath(petal, Color(0xFFEC7FA0), 0.16f + random.nextFloat() * 0.24f)
            }
        }
    }),

    NightRain({
        vertical(listOf(Color(0xFF1B2735), Color(0xFF121B26), Color(0xFF0B1017)))
        val random = Random(30)
        repeat(12) {
            val lamp = Offset(size.width * random.nextFloat(), size.height * (0.80f + random.nextFloat() * 0.18f))
            val color = if (it % 3 == 0) Color(0xFF7CB8FF) else Color(0xFFFFB454)
            drawCircle(color, (8 + random.nextFloat() * 20) * u, lamp, alpha = 0.10f + random.nextFloat() * 0.12f)
        }
        repeat(130) {
            val x = size.width * random.nextFloat() * 1.1f
            val y = size.height * random.nextFloat()
            val length = (14 + random.nextFloat() * 34) * u
            line(x, y, x - length * 0.22f, y + length, Color(0xFFBBD7F2), 0.9f, 0.06f + random.nextFloat() * 0.16f)
        }
    }),

    ZenGarden({
        val rake = Color(0xFF8E8770)
        val stone = at(0.80f, 0.80f)
        var y = 0f
        while (y < size.height + 60 * u) {
            // Raked lines, which bend around the stone.
            val sand = Path()
            var x = 0f
            while (x <= size.width + 8 * u) {
                val dx = (x - stone.x) / (64 * u)
                val dy = (y - stone.y) / (64 * u)
                val push = 34 * u * exp(-(dx * dx + dy * dy)) * if (y < stone.y) -1 else 1
                val py = y + push + 3 * u * sin(x / (46 * u))
                if (x == 0f) sand.moveTo(x, py) else sand.lineTo(x, py)
                x += 8 * u
            }
            drawPath(sand, rake, 0.24f, Stroke(1.1f * u))
            y += 13 * u
        }
        drawOval(Color(0xFF5E6459), Offset(stone.x - 32 * u, stone.y - 21 * u), Size(64 * u, 42 * u), 0.95f)
        drawOval(Color(0xFF7B8274), Offset(stone.x - 24 * u, stone.y - 17 * u), Size(38 * u, 19 * u), 0.8f)
        drawOval(Color(0xFF6B8E4E), Offset(stone.x + 14 * u, stone.y + 8 * u), Size(24 * u, 13 * u), 0.9f)
    }),

    Pocket({
        grid(4 * u, Color(0xFF6E7F2A), 0.6f, 0.13f)
        val dark = Color(0xFF6F8231)
        val cell = 7 * u
        fun sprite(x: Float, y: Float, rows: List<String>) = rows.forEachIndexed { r, row ->
            row.forEachIndexed { c, mark ->
                if (mark == '#') drawRect(dark, Offset(x + c * cell, y + r * cell), Size(cell, cell), 0.55f)
            }
        }
        val cloud = listOf("....###.....", "..#####.##..", ".##########.", "############", "############")
        sprite(size.width * 0.70f, size.height * 0.075f, cloud)
        sprite(size.width * 0.74f, size.height * 0.62f, cloud)
        val ground = size.height * 0.93f
        drawRect(dark, Offset(0f, ground), Size(size.width, size.height - ground), 0.55f)
        sprite(
            size.width * 0.74f, ground - 7 * cell,
            listOf("..#..", "..#.#", "#.#.#", "#.###", "###..", "..#..", "..#..")
        )
    }),

    Dunes({
        vertical(listOf(Color(0xFFFBEBD0), Color(0xFFF8DFBB), Color(0xFFF2CFA0)))
        drawCircle(Color(0xFFFFFBF0), 34 * u, at(0.82f, 0.12f), alpha = 0.9f)
        ridge(0.70f, 26f, 1.1f, 0.2f, Color(0xFFEFC692))
        ridge(0.79f, 34f, 0.8f, 2.4f, Color(0xFFE6B57C))
        ridge(0.89f, 26f, 1.0f, 4.2f, Color(0xFFDBA268))
    }),

    MistyPeaks({
        vertical(listOf(Color(0xFFEDF2F4), Color(0xFFDDE6EA), Color(0xFFCBD8DF)))
        peaks(0.66f, 92f, seed = 2, color = Color(0xFFC3D2DA))
        peaks(0.76f, 78f, seed = 6, color = Color(0xFFAEC2CD))
        peaks(0.87f, 62f, seed = 14, color = Color(0xFF97AFBD))
    })
}

/** The current theme's picture, or null for a plain colour. */
val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** One unit: the screen's short side is always 400 of them. */
private val DrawScope.u: Float get() = size.minDimension / 400f

private fun DrawScope.at(x: Float, y: Float) = Offset(size.width * x, size.height * y)

private fun DrawScope.vertical(colors: List<Color>) = drawRect(Brush.verticalGradient(colors))

/** A soft light at a place, [radius] screen widths wide. */
private fun DrawScope.glow(x: Float, y: Float, radius: Float, color: Color, alpha: Float) {
    val r = size.width * radius
    drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), at(x, y), r), r, at(x, y), alpha)
}

private fun DrawScope.line(
    x1: Float, y1: Float, x2: Float, y2: Float, color: Color, width: Float, alpha: Float
) = drawLine(color, Offset(x1, y1), Offset(x2, y2), width * u, alpha = alpha)

private fun DrawScope.circle(center: Offset, radius: Float, color: Color, width: Float, alpha: Float) =
    drawCircle(color, radius * u, center, alpha, Stroke(width * u))

private fun DrawScope.grid(step: Float, color: Color, width: Float, alpha: Float) {
    var x = step
    while (x < size.width) {
        line(x, 0f, x, size.height, color, width, alpha)
        x += step
    }
    var y = step
    while (y < size.height) {
        line(0f, y, size.width, y, color, width, alpha)
        y += step
    }
}

private fun DrawScope.stars(seed: Int, count: Int, color: Color, upTo: Float) {
    val random = Random(seed)
    repeat(count) {
        val center = Offset(size.width * random.nextFloat(), size.height * upTo * random.nextFloat())
        drawCircle(color, (0.4f + random.nextFloat() * 0.9f) * u, center, alpha = 0.15f + random.nextFloat() * 0.5f)
    }
}

private fun crescent(center: Offset, radius: Float): Path {
    val full = Path().apply { addOval(Rect(center, radius)) }
    val shade = Path().apply { addOval(Rect(center + Offset(-radius * 0.45f, -radius * 0.2f), radius * 0.92f)) }
    return Path.combine(PathOperation.Difference, full, shade)
}

private fun DrawScope.halftone(center: Offset, radius: Float, color: Color, alpha: Float) {
    val step = 8 * u
    val r = radius * u
    var y = -r
    var row = 0
    while (y <= r) {
        var x = -r + if (row % 2 == 0) 0f else step / 2
        while (x <= r) {
            val away = sqrt(x * x + y * y) / r
            if (away < 1f) drawCircle(color, step * 0.46f * (1f - away * 0.75f), center + Offset(x, y), alpha)
            x += step
        }
        y += step * 0.87f
        row++
    }
}

private fun DrawScope.contour(center: Offset, rings: Int, step: Float, seed: Int) {
    val random = Random(seed)
    val a = random.nextFloat() * 6f
    val b = random.nextFloat() * 6f
    for (ring in 1..rings) {
        val path = Path()
        for (i in 0..72) {
            val angle = i / 72f * 2 * PI.toFloat()
            val wobble = 1f + 0.16f * sin(2 * angle + a) + 0.09f * sin(3 * angle + b + ring * 0.12f)
            val r = ring * step * wobble * u
            val x = center.x + cos(angle) * r
            val y = center.y + sin(angle) * r * 1.15f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, Color(0xFFCFE0C8), if (ring % 4 == 0) 0.30f else 0.15f, Stroke((if (ring % 4 == 0) 1.4f else 0.9f) * u))
    }
}

/** A dune across the screen, [waves] waves wide. */
private fun DrawScope.ridge(top: Float, height: Float, waves: Float, phase: Float, color: Color) {
    val path = Path()
    path.moveTo(0f, size.height)
    for (i in 0..40) {
        val x = i / 40f
        path.lineTo(size.width * x, size.height * top - height * u * sin(phase + x * waves * 2 * PI.toFloat()))
    }
    path.lineTo(size.width, size.height)
    path.close()
    drawPath(path, color)
}

private fun DrawScope.peaks(top: Float, height: Float, seed: Int, color: Color) {
    val random = Random(seed)
    val path = Path()
    path.moveTo(0f, size.height)
    val points = 16
    var up = random.nextBoolean()
    for (i in 0..points) {
        val lift = (if (up) 0.45f + random.nextFloat() * 0.55f else random.nextFloat() * 0.35f) * height * u
        path.lineTo(size.width * i / points, size.height * top - lift)
        up = !up
    }
    path.lineTo(size.width, size.height)
    path.close()
    drawPath(path, Brush.verticalGradient(listOf(color, color.copy(alpha = 0.55f)), size.height * top - height * u, size.height))
}
