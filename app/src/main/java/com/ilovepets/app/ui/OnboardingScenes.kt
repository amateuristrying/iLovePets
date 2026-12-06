package com.ilovepets.app.ui

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/*
 * The welcome illustration (res/drawable/welcome_art.xml), split into parts so each animal can move.
 * Coordinates are the vector's own 422 x 434 viewport.
 *
 * Timeline, in seconds from first frame:
 *   0.0 - 1.9  intro: ground, bowl, dog, cat, then the bird flies in and draws its trail.
 *   1.4 on     idle loops on different periods so they never line up:
 *              cat waves a paw (7.5 s), dog pants with its tongue out (6.2 s),
 *              bird flaps twice (3.4 s), blinks, tail swish, fish swim, bubbles.
 */

private const val VIEW_W = 422f
private const val VIEW_H = 434f
private const val INTRO_END = 1.4f

private val SceneInk = Color(0xFF141511)
private val SceneYellow = Color(0xFFFFC535)
private val ScenePaw = Color(0xFFEAE1D3)
private val Tongue = Color(0xFFF2899A)
private val PawPad = Color(0xFFF6AAB6)

private fun svg(d: String): Path = PathParser().parsePathString(d).toPath()

private class ScenePaths {
    val paw = svg("M12,25 C12,20 20,13 23,13 C28,13 36,21 35,26 C33,32 27,28 23,28 C19,28 12,33 12,25z M7,16 a3.7,5 0 1,0 0,-10 a3.7,5 0 1,0 0,10 M16,10 a3.7,5 0 1,0 0,-10 a3.7,5 0 1,0 0,10 M27,10 a3.7,5 0 1,0 0,-10 a3.7,5 0 1,0 0,10 M37,17 a3.7,5 0 1,0 0,-10 a3.7,5 0 1,0 0,10")

    val birdBody = svg("M251,35 Q258,78 291,78 Q305,76 320,72 M311,75 L304,69 M315,79 L309,75 M255,36 L248,31 L256,33 M254,32 L247,26 L255,28 Q259,30 259,34")
    val birdWing = svg("M279,45 Q271,28 275,22 C280,12 292,23 298,33 C304,41 314,37 322,35 Q324,45 312,49 Q318,51 304,57 Q307,58 291,63")
    val birdEye = svg("M262,39 a2.4,2.4 0 1,0 0,-4.8 a2.4,2.4 0 1,0 0,4.8")
    val birdSpot = svg("M274,59 C267,47 278,49 283,52 C293,59 299,66 293,71 C285,76 278,68 274,59z")
    val trail = svg("M313,103 C337,123 376,123 374,106 C372,91 354,97 355,115 C356,129 376,142 405,143")

    val dog = svg("M86,257 C79,247 101,201 121,177 C132,163 149,144 155,146 C160,149 149,169 146,180 C163,174 176,168 185,178 C197,189 198,205 217,202 C226,199 232,201 239,207 C237,224 243,231 231,240 C214,251 185,249 181,266 C179,277 192,308 200,330 C215,371 223,409 222,420 M158,176 C164,164 177,149 184,148 C187,152 180,166 176,173 M105,260 C97,281 86,296 77,316 M198,375 C194,398 191,409 182,419 M193,400 Q196,414 201,418")
    val dogEye = svg("M188,204 C194,202 197,217 191,218 C185,220 183,206 188,204z")
    val dogNose = svg("M230,201 C246,197 248,210 240,212 C231,215 222,205 230,201z")
    val tongue = svg("M211,248 C209,262 213,271 220,271 C227,271 231,262 228,242z")
    val tongueEdge = svg("M211,248 C209,262 213,271 220,271 C227,271 231,262 228,242")
    val tongueCrease = svg("M219.5,251 Q220.5,256 219.5,262")

    val catBody = svg("M245,396 C238,372 242,353 251,331 C260,304 243,298 250,281 Q254,265 282,254 L294,238 Q297,236 302,254 L326,266 Q339,258 343,258 C347,261 336,299 338,312 C339,335 353,349 363,372 Q374,394 363,420 M254,405 L260,420 M282,376 Q269,399 279,420 M312,420 C290,402 305,369 329,375")
    val catTail = svg("M378,420 C411,394 409,352 400,320 C393,294 371,296 373,317 C374,333 398,372 378,395")
    val catFace = svg("M239,262 L258,273 M234,275 L256,279 M318,289 L340,296 M316,295 L330,306 M274,285 Q278,292 283,285 Q280,293 286,294")
    val catEyeLeft = svg("M269,267 C274,264 278,269 274,273 C270,278 265,271 269,267z")
    val catEyeRight = svg("M299,276 C304,273 307,280 303,284 C298,285 296,280 299,276z")
    val catNose = svg("M280,279 Q285,275 288,280 Q288,284 282,285 Q278,284 280,279z")
    val arm = Path()

    val bowl = svg("M19,322 H107 M22,334 C9,347 4,362 6,379 C8,400 25,418 47,420 H100 C126,419 144,397 144,373 C144,356 136,344 124,333")
    val water = svg("M15,346 C25,350 35,339 47,344 Q57,350 69,345 Q79,341 89,345 Q99,350 110,345 Q123,342 134,346")
    val fishFill = svg("M43,387 Q57,390 64,399 L69,390 C85,396 101,382 103,372 C95,362 80,364 69,375 L59,383 Q43,371 43,387z")
    val fishLine = svg("M43,384 Q49,386 54,389 Q47,397 48,400 Q55,404 64,393 C78,399 98,387 103,373 C95,362 81,364 66,376 L59,383 Q46,375 43,380z M68,374 L62,368 Q69,361 78,367 M79,394 Q80,401 72,402 M82,370 Q79,383 91,387 M70,379 L73,388 M77,375 L80,384")
    val fishEye = svg("M91,370 a2.7,2.7 0 1,0 0,5.4 a2.7,2.7 0 1,0 0,-5.4")

    val ground = svg("M7,418 H35 M111,421 H266 M271,421 H313 M377,421 H412")

    private val trailMeasure = PathMeasure().apply { setPath(trail, false) }
    private val trailPart = Path()

    fun trailUpTo(progress: Float): Path {
        if (progress >= 1f) return trail
        trailPart.reset()
        trailMeasure.getSegment(0f, trailMeasure.length * progress, trailPart, true)
        return trailPart
    }

    /**
     * The waving front paw, drawn around its shoulder and pointing down (+y).
     * [raise] 0 lies exactly on the resting leg; 1 is a rounded mitten.
     */
    fun armPath(raise: Float): Path = arm.apply {
        fun x(rest: Float, up: Float) = lerp(rest, up, raise)
        reset()
        moveTo(x(14f, 11f), x(4f, 2f))
        quadraticTo(x(1f, 12f), x(27f, 24f), x(11f, 12f), x(48f, 46f))
        cubicTo(x(8f, 12f), x(52f, 62f), x(-3f, -12f), x(53f, 62f), x(-8f, -12f), x(48f, 46f))
        lineTo(x(-14f, -12f), x(33f, 4f))
    }
}

// ---- small GSAP-style easing toolkit ----

private fun span(t: Float, start: Float, end: Float) = ((t - start) / (end - start)).coerceIn(0f, 1f)
private fun lerp(a: Float, b: Float, x: Float) = a + (b - a) * x
private fun easeOutCubic(x: Float) = 1f - (1f - x) * (1f - x) * (1f - x)
private fun easeInOutSine(x: Float) = (1f - cos(PI.toFloat() * x)) / 2f
private fun backOut(x: Float, s: Float = 1.7f): Float {
    val p = x - 1f
    return 1f + (s + 1f) * p * p * p + s * p * p
}
private fun wave(t: Float, period: Float, phase: Float = 0f) = sin(2f * PI.toFloat() * (t / period + phase))

/** Eyelid: 1 = open. A quick close and open every [period] seconds, optionally twice. */
private fun blink(t: Float, period: Float, offset: Float, double: Boolean = false): Float {
    val local = (t + offset).mod(period)
    fun one(at: Float): Float {
        val p = span(local, at, at + 0.16f)
        return if (p <= 0f || p >= 1f) 1f else 1f - 0.92f * sin(PI.toFloat() * p)
    }
    return if (double) min(one(0f), one(0.26f)) else one(0f)
}

private fun DrawScope.ink(path: Path, width: Float, alpha: Float = 1f) =
    drawPath(path, SceneInk, alpha = alpha, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))

private inline fun DrawScope.at(dx: Float, dy: Float, crossinline block: DrawScope.() -> Unit) =
    withTransform({ translate(dx, dy) }) { block() }

/** Seconds since the scene appeared, ticking every frame; frozen when the phone has animations off. */
@Composable
private fun rememberSceneClock(skipIntro: Boolean): Pair<androidx.compose.runtime.MutableFloatState, Boolean> {
    val context = LocalContext.current
    val still = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val clock = remember { mutableFloatStateOf(if (skipIntro || still) 3f else 0f) }
    LaunchedEffect(still) {
        if (still) return@LaunchedEffect
        val from = clock.floatValue
        var origin = -1L
        while (true) {
            androidx.compose.runtime.withFrameNanos { now ->
                if (origin < 0) origin = now
                clock.floatValue = from + (now - origin) / 1_000_000_000f
            }
        }
    }
    return clock to still
}

@Composable
internal fun WelcomeScene(modifier: Modifier = Modifier, skipIntro: Boolean = false) {
    val paths = remember { ScenePaths() }
    val (clock, still) = rememberSceneClock(skipIntro)

    Canvas(modifier) {
        val t = clock.floatValue
        val idle = if (still) 0f else (t - INTRO_END).coerceAtLeast(0f)
        val fit = min(size.width / VIEW_W, size.height / VIEW_H)
        withTransform({
            translate((size.width - VIEW_W * fit) / 2f, (size.height - VIEW_H * fit) / 2f)
            scale(fit, fit, Offset.Zero)
        }) {
            drawPaws(paths, t, idle)
            drawBird(paths, t, idle, still)
            drawDog(paths, t, idle, still)
            drawCat(paths, t, idle, still)
            drawBowl(paths, t, idle, still)
            val g = easeOutCubic(span(t, 0f, 0.6f))
            withTransform({ scale(lerp(0.4f, 1f, g), 1f, Offset(VIEW_W / 2f, 420f)) }) { ink(paths.ground, 3.8f, g) }
        }
    }
}

private fun DrawScope.drawPaws(p: ScenePaths, t: Float, idle: Float) {
    val show = easeOutCubic(span(t, 1.2f, 1.9f))
    if (show <= 0f) return
    listOf(Triple(28f, 0f, 0.93f), Triple(355f, 0f, 0.88f), Triple(357f, 182f, 0.87f)).forEachIndexed { i, (x, y, s) ->
        val drift = 2.2f * wave(idle, 5.5f, i * 0.3f)
        withTransform({
            translate(x, y + drift + (1f - show) * 8f)
            scale(s * lerp(0.7f, 1f, show), s * lerp(0.7f, 1f, show), Offset(23f, 17f))
        }) { drawPath(p.paw, ScenePaw, alpha = show) }
    }
}

private fun DrawScope.drawBird(p: ScenePaths, t: Float, idle: Float, still: Boolean, trail: Boolean = true) {
    val arrive = span(t, 0.55f, 1.4f)
    if (arrive <= 0f) return
    val glide = easeOutCubic(arrive)
    // Two quick flaps every 3.4 s, plus a constant shiver while flying in.
    val cycle = idle.mod(3.4f)
    val burst = if (cycle < 0.7f) (1f - cos(2f * PI.toFloat() * cycle / 0.35f)) / 2f else 0f
    val flying = if (arrive < 1f) (1f - cos(2f * PI.toFloat() * t / 0.22f)) / 2f else 0f
    val flap = if (still) 0f else maxOf(burst, flying)
    val bob = if (still) 0f else 3f * wave(idle, 2.6f) - 3.5f * burst
    at(7f + (1f - glide) * 80f, 14f + bob - (1f - glide) * 60f) {
        val pivot = Offset(286f, 56f)
        withTransform({
            rotate(14f * flap, pivot)
            scale(1f, 1f - 0.85f * flap, pivot)
        }) { ink(p.birdWing, 3.4f, glide) }
        ink(p.birdBody, 3.4f, glide)
        drawPath(p.birdEye, SceneInk, alpha = glide)
        drawPath(p.birdSpot, SceneYellow, alpha = glide)
    }
    if (trail) ink(p.trailUpTo(easeInOutSine(span(t, 1.0f, 1.75f))), 2.5f)
}

private fun DrawScope.drawDog(p: ScenePaths, t: Float, idle: Float, still: Boolean) {
    val show = span(t, 0.2f, 0.85f)
    if (show <= 0f) return
    val rise = (1f - backOut(show)) * 26f
    // Tongue: pops out, pants, tucks back in, rests (6.2 s).
    val d = (idle + 5.6f).mod(6.2f)
    val tongue = when {
        still -> 1f
        d < 0.45f -> backOut(d / 0.45f, 2.4f)
        d < 4.6f -> 1f + 0.1f * wave(d - 0.45f, 0.42f)
        d < 5.0f -> 1f - easeInOutSine((d - 4.6f) / 0.4f)
        else -> 0f
    } * if (t < INTRO_END && !still) 0f else 1f
    val panting = if (!still && d in 0.45f..4.6f) 1f else 0f
    val breath = 1f + 0.012f * wave(idle, if (panting > 0f) 0.42f else 3.2f)
    val eye = if (still) 1f else blink(idle, 4.3f, 1.1f)
    at(1f, rise) {
        withTransform({ scale(1f, breath, Offset(200f, 420f)) }) {
            if (tongue > 0.01f) {
                val root = Offset(219.5f, 245f)
                withTransform({
                    rotate(3f * wave(idle, 0.84f) * panting, root)
                    scale(1f, tongue, root)
                }) {
                    drawPath(p.tongue, Tongue, alpha = easeOutCubic(show))
                    ink(p.tongueEdge, 3f, easeOutCubic(show))
                    ink(p.tongueCrease, 2.2f, easeOutCubic(show) * 0.7f)
                }
            }
            ink(p.dog, 4.5f, easeOutCubic(show))
            withTransform({ scale(1f, eye, Offset(190f, 211f)) }) { drawPath(p.dogEye, SceneInk, alpha = easeOutCubic(show)) }
            drawPath(p.dogNose, SceneInk, alpha = easeOutCubic(show))
        }
    }
}

private fun DrawScope.drawCat(p: ScenePaths, t: Float, idle: Float, still: Boolean) {
    val show = span(t, 0.35f, 1.0f)
    if (show <= 0f) return
    val alpha = easeOutCubic(show)
    val rise = (1f - backOut(show)) * 26f
    // Paw: rest, lift, three waves, lower (7.5 s).
    val c = (idle + 6.6f).mod(7.5f)
    val (angle, raised) = when {
        still -> 0f to 0f
        c < 1.0f -> 0f to 0f
        c < 1.55f -> span(c, 1.0f, 1.55f).let { 165f * backOut(it) to easeOutCubic(it) }
        c < 3.35f -> 165f - 13f * wave(c - 1.55f, 0.6f) to 1f
        c < 3.95f -> span(c, 3.35f, 3.95f).let { 165f * (1f - easeInOutSine(it)) to 1f - easeInOutSine(it) }
        else -> 0f to 0f
    }
    val breath = 1f + 0.01f * wave(idle, 3.6f, 0.4f)
    at(0f, rise) {
        withTransform({ scale(1f, breath, Offset(300f, 420f)) }) {
            withTransform({ rotate(if (still) 0f else 4.5f * wave(idle, 4.4f), Offset(378f, 420f)) }) {
                ink(p.catTail, 4.3f, alpha)
            }
            ink(p.catBody, 4.3f, alpha)
            ink(p.catFace, 3f, alpha)
            val eye = if (still) 1f else blink(idle, 5.1f, 2.7f, double = true)
            withTransform({ scale(1f, eye, Offset(271.5f, 270f)) }) { drawPath(p.catEyeLeft, SceneInk, alpha = alpha) }
            withTransform({ scale(1f, eye, Offset(301.5f, 280f)) }) { drawPath(p.catEyeRight, SceneInk, alpha = alpha) }
            drawPath(p.catNose, SceneInk, alpha = alpha)
            if (raised > 0f) {
                withTransform({
                    translate(268f, 372f)
                    rotate(angle, Offset.Zero)
                }) {
                    val arm = p.armPath(raised)
                    drawPath(arm, Cream)
                    ink(arm, 4.3f)
                    drawOval(PawPad, Offset(-6.5f, 37f), androidx.compose.ui.geometry.Size(13f, 10f), alpha = raised)
                    listOf(-6f to 51f, 0f to 53.5f, 6f to 51f).forEach { (x, y) ->
                        drawCircle(PawPad, 2.4f, Offset(x, y), alpha = raised)
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawBowl(p: ScenePaths, t: Float, idle: Float, still: Boolean) {
    val show = easeOutCubic(span(t, 0.1f, 0.7f))
    if (show <= 0f) return
    at(0f, -3f + (1f - show) * 16f) {
        ink(p.bowl, 3.7f, show)
        at(if (still) 0f else 1.6f * wave(idle, 3f), 0f) { ink(p.water, 3.7f, show) }
        val swimX = if (still) 0f else 4.5f * wave(idle, 4.2f)
        val swimY = if (still) 0f else 1.8f * wave(idle, 2.1f, 0.25f)
        withTransform({
            translate(swimX, swimY)
            rotate(if (still) 0f else 4f * wave(idle, 2.1f, 0.5f), Offset(72f, 383f))
        }) {
            drawPath(p.fishFill, SceneYellow, alpha = show)
            ink(p.fishLine, 3.1f, show)
            drawPath(p.fishEye, SceneInk, alpha = show)
        }
        // Bubbles: the two in the drawing bob; three small ones rise from the fish and pop.
        listOf(Offset(33f, 365f), Offset(118f, 398f)).forEachIndexed { i, o ->
            val bob = if (still) 0f else 2.5f * wave(idle, 2.8f, i * 0.5f)
            drawCircle(SceneInk, 5f, o.copy(y = o.y + bob), alpha = show, style = Stroke(3.1f))
        }
        if (!still && t > INTRO_END) {
            repeat(3) { i ->
                val ph = (idle / 2.4f + i / 3f).mod(1f)
                val o = Offset(105f + swimX + 2f * sin(ph * 7f), 369f + swimY - ph * 19f)
                drawCircle(SceneInk, 1.4f + 1.4f * ph, o, alpha = sin(PI.toFloat() * ph) * 0.8f, style = Stroke(1.8f))
            }
        }
    }
}

// ======================================================================================
// Role screen: five floating bubbles (res/drawable/roles_art.xml, 408 x 408 viewport).
//   intro 0 - 1.5 s: each ring sweeps round and pops in with its pet, sparks flick on,
//   trails draw, paws fade in.
//   idle: every bubble drifts on its own period; the pets reuse the welcome actions
//   (bird flaps, cat waves, dog pants, fish swims) and the turtle strolls and looks up.
// ======================================================================================

private const val ROLES_SIZE = 408f
private const val ROLES_INTRO = 1.5f

private class RolesPaths {
    val sparksBird = svg("M38,50 L31,47 M42,45 L36,37")
    val sparksCat = svg("M350,63 L354,54 M361,68 L367,61 M365,76 L375,74")
    val sparksDog = svg("M219,188 L220,175 M228,194 L238,184 M236,205 L250,200")
    val sparksTurtle = svg("M360,328 L365,321 M367,334 L376,332")
    val birdTrail = svg("M96,101 C107,123 132,137 151,125")
    val ribbon = svg("M309,254 C326,269 347,251 354,233 C362,215 375,206 396,212")
    val fishBubbles = listOf(Offset(86f, 316f) to 3f, Offset(94f, 305.3f) to 2.3f)

    val turtleHead = svg("M8,63 C1,59 1,44 9,42 C19,38 25,51 28,62 Q33,66 34,72")
    val turtleSmile = svg("M12,61 Q17,62 20,59")
    val turtleEye = svg("M13,50 a2.5,2.5 0 1,0 0,5 a2.5,2.5 0 1,0 0,-5")
    val turtleShell = svg("M30,68 Q47,40 65,43 Q85,45 92,70 L102,72 Q96,78 88,78 M30,68 Q48,87 91,73 M34,76 Q50,91 87,80 M45,52 L57,61 L72,61 L81,50 M57,61 L53,77 M72,61 L78,76")
    val turtleFront = svg("M41,81 L36,94 L48,94 L56,85")
    val turtleBack = svg("M75,85 L83,94 H94 L88,80")

    private val measure = PathMeasure()
    private val part = Path()
    fun trimmed(path: Path, progress: Float): Path {
        if (progress >= 1f) return path
        part.reset()
        measure.setPath(path, false)
        measure.getSegment(0f, measure.length * progress, part, true)
        return part
    }
}

private data class Bubble(val cx: Float, val cy: Float, val r: Float, val color: Color, val delay: Float, val drift: Float)

private val BirdBubble = Bubble(74f, 70f, 61f, SceneYellow, 0.12f, 4.6f)
private val CatBubble = Bubble(331f, 101f, 67f, SceneYellow, 0.22f, 5.3f)
private val DogBubble = Bubble(193f, 219f, 83f, Color(0xFF0065EF), 0f, 6.1f)
private val FishBubble = Bubble(64f, 327f, 60f, Color(0xFF0065EF), 0.32f, 5.0f)
private val TurtleBubble = Bubble(340f, 345f, 55f, SceneYellow, 0.42f, 4.2f)

/** Spark flick: a quick pop outward, then a slow settle (0..1 envelope every [period] s). */
private fun flick(t: Float, period: Float, offset: Float): Float {
    val local = (t + offset).mod(period)
    return when {
        local < 0.16f -> easeOutCubic(local / 0.16f)
        local < 0.9f -> 1f - easeInOutSine((local - 0.16f) / 0.74f)
        else -> 0f
    }
}

@Composable
internal fun RolesScene(modifier: Modifier = Modifier, skipIntro: Boolean = false) {
    val paths = remember { ScenePaths() }
    val roles = remember { RolesPaths() }
    val (clock, still) = rememberSceneClock(skipIntro)
    val clipBubble = remember { Path() }
    Canvas(modifier) {
        val t = clock.floatValue
        val idle = if (still) 0f else (t - ROLES_INTRO).coerceAtLeast(0f)
        val fit = min(size.width / ROLES_SIZE, size.height / ROLES_SIZE)
        withTransform({
            translate((size.width - ROLES_SIZE * fit) / 2f, (size.height - ROLES_SIZE * fit) / 2f)
            scale(fit, fit, Offset.Zero)
        }) {
            // Background paws.
            val paws = easeOutCubic(span(t, 0.8f, 1.5f))
            listOf(Triple(177f, 34f, 0.92f), Triple(22f, 186f, 0.9f), Triple(201f, 375f, 0.85f)).forEachIndexed { i, (x, y, s) ->
                val drift = if (still) 0f else 2f * wave(idle, 5.8f, i * 0.33f)
                withTransform({ translate(x, y + drift + (1f - paws) * 8f); scale(s, s, Offset.Zero) }) {
                    drawPath(paths.paw, ScenePaw, alpha = paws)
                }
            }
            // Trails sit outside the bubbles.
            ink(roles.trimmed(roles.birdTrail, easeInOutSine(span(t, 0.7f, 1.3f))), 2.2f)
            val ribbon = easeInOutSine(span(t, 0.8f, 1.5f))
            withTransform({ translate(0f, if (still) 0f else 2.5f * wave(idle, 4.8f, 0.6f)) }) {
                drawPath(roles.trimmed(roles.ribbon, ribbon), SceneYellow,
                    style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            bubble(DogBubble, t, idle, still, clipBubble) {
                withTransform({ translate(63f, 63f); scale(0.76f, 0.76f, Offset.Zero); translate(-1f, 0f) }) {
                    drawDog(paths, 10f, idle + 2.0f, still)
                }
            }
            sparks(roles.sparksDog, DogBubble, Offset(232f, 191f), t, idle, still, period = 6.2f, offset = 7.6f)

            bubble(BirdBubble, t, idle, still, clipBubble, clip = false) {
                withTransform({ translate(-258f, 15f); scale(1.17f, 1.17f, Offset.Zero); translate(-7f, -14f) }) {
                    drawBird(paths, 10f, idle + 1.2f, still, trail = false)
                }
            }
            sparks(roles.sparksBird, BirdBubble, Offset(37f, 45f), t, idle, still, period = 3.4f, offset = 1.2f)

            bubble(CatBubble, t, idle, still, clipBubble) {
                withTransform({ translate(124f, -114f); scale(0.66f, 0.66f, Offset.Zero) }) {
                    drawCat(paths, 10f, idle + 3.3f, still)
                }
            }
            sparks(roles.sparksCat, CatBubble, Offset(362f, 66f), t, idle, still, period = 7.5f, offset = 8.9f)

            bubble(FishBubble, t, idle, still, clipBubble, clip = false) {
                withTransform({ translate(13f, 84f); scale(0.69f, 0.69f, Offset.Zero); translate(0f, 3f) }) {
                    drawBowl(paths, 10f, idle + 0.5f, still)
                }
                // The two yellow bubbles above the bowl rise and fade on a loop.
                roles.fishBubbles.forEachIndexed { i, (o, r) ->
                    val ph = if (still) 0.35f else (idle / 3.2f + i * 0.5f).mod(1f)
                    drawCircle(SceneYellow, r * lerp(0.7f, 1.2f, ph), o.copy(y = o.y + 6f - ph * 16f),
                        alpha = sin(PI.toFloat() * ph), style = Stroke(2f))
                }
            }

            bubble(TurtleBubble, t, idle, still, clipBubble, clip = false) {
                withTransform({ translate(297f, 289f); scale(0.83f, 0.83f, Offset.Zero) }) {
                    drawTurtle(roles, idle, still)
                }
            }
            sparks(roles.sparksTurtle, TurtleBubble, Offset(367f, 329f), t, idle, still, period = 6.4f, offset = 4.9f)
        }
    }
}

/** One ring and its pet: sweeps round, pops in with a little overshoot, then drifts. */
private inline fun DrawScope.bubble(
    b: Bubble, t: Float, idle: Float, still: Boolean, mask: Path, clip: Boolean = true,
    crossinline content: DrawScope.() -> Unit,
) {
    val p = span(t, b.delay, b.delay + 0.75f)
    if (p <= 0f) return
    val pop = lerp(0.4f, 1f, backOut(p, 2f))
    val float = if (still) 0f else 3.5f * wave(idle, b.drift, b.delay * 3f)
    val center = Offset(b.cx, b.cy)
    withTransform({
        translate(0f, float)
        scale(pop, pop, center)
    }) {
        drawArc(
            b.color, -90f, 360f * easeOutCubic(span(t, b.delay, b.delay + 0.6f)), false,
            topLeft = Offset(b.cx - b.r, b.cy - b.r), size = androidx.compose.ui.geometry.Size(b.r * 2f, b.r * 2f),
            style = Stroke(2.8f, cap = StrokeCap.Round),
        )
        val inner = easeOutCubic(span(t, b.delay + 0.15f, b.delay + 0.75f))
        if (inner > 0f) {
            withTransform({ scale(lerp(0.7f, 1f, inner), lerp(0.7f, 1f, inner), center) }) {
                fade(inner, Offset(b.cx - b.r * 1.6f, b.cy - b.r * 1.6f), b.r * 3.2f) {
                    if (clip) {
                        mask.reset()
                        mask.addOval(androidx.compose.ui.geometry.Rect(center, b.r))
                        clipPath(mask) { content() }
                    } else content()
                }
            }
        }
    }
}

/** Draws [block] into a translucent layer while it fades in; straight through once opaque. */
private inline fun DrawScope.fade(alpha: Float, origin: Offset, extent: Float, crossinline block: DrawScope.() -> Unit) {
    if (alpha >= 1f) { block(); return }
    drawContext.canvas.saveLayer(
        androidx.compose.ui.geometry.Rect(origin, androidx.compose.ui.geometry.Size(extent, extent)),
        androidx.compose.ui.graphics.Paint().apply { this.alpha = alpha },
    )
    block()
    drawContext.canvas.restore()
}

/** Little blue "excited" marks beside a bubble: flick outward whenever that pet acts. */
private fun DrawScope.sparks(
    path: Path, b: Bubble, anchor: Offset, t: Float, idle: Float, still: Boolean, period: Float, offset: Float,
) {
    val intro = easeOutCubic(span(t, b.delay + 0.5f, b.delay + 0.9f))
    if (intro <= 0f) return
    val kick = if (still || t < ROLES_INTRO) 0f else flick(idle, period, offset)
    val float = if (still) 0f else 3.5f * wave(idle, b.drift, b.delay * 3f)
    val dx = anchor.x - b.cx
    val dy = anchor.y - b.cy
    val len = kotlin.math.sqrt(dx * dx + dy * dy)
    withTransform({
        translate(dx / len * 4f * kick, float + dy / len * 4f * kick)
        scale(lerp(0.4f, 1f, intro) * (1f + 0.25f * kick), lerp(0.4f, 1f, intro) * (1f + 0.25f * kick), anchor)
    }) {
        drawPath(path, Color(0xFF0065EF), alpha = intro * (0.7f + 0.3f * kick),
            style = Stroke(2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Turtle strolls in place (legs alternate, shell rocks) and looks up now and then. */
private fun DrawScope.drawTurtle(p: RolesPaths, idle: Float, still: Boolean) {
    val step = if (still) 0f else wave(idle, 1.3f)
    val rock = if (still) 0f else kotlin.math.abs(wave(idle, 1.3f)) * -1.4f
    val look = (idle + 4.9f).mod(6.4f).let { c ->
        when {
            still -> 0f
            c < 0.5f -> easeOutCubic(c / 0.5f)
            c < 1.9f -> 1f
            c < 2.4f -> 1f - easeInOutSine((c - 1.9f) / 0.5f)
            else -> 0f
        }
    }
    withTransform({ rotate(7f * step, Offset(46f, 82f)) }) { ink(p.turtleFront, 3.1f) }
    withTransform({ rotate(-7f * step, Offset(82f, 82f)) }) { ink(p.turtleBack, 3.1f) }
    at(0f, rock) {
        ink(p.turtleShell, 3.1f)
        withTransform({ rotate(-16f * look + 2f * step, Offset(31f, 68f)) }) {
            ink(p.turtleHead, 3.1f)
            ink(p.turtleSmile, 3.1f)
            val lid = if (still) 1f else blink(idle, 3.9f, 0.7f)
            withTransform({ scale(1f, lid, Offset(13f, 52.5f)) }) { drawPath(p.turtleEye, SceneInk) }
        }
    }
}
