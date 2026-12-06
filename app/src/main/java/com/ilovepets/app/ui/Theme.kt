package com.ilovepets.app.ui

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val Cream = Color(0xFFFCF5E9)
internal val Ink = Color(0xFF131511)
internal val Blue = Color(0xFF0065EF)
internal val Yellow = Color(0xFFFFC53A)
internal val SoftBlue = Color(0xFFE2EEFF)
internal val SoftYellow = Color(0xFFFFF0CA)
internal val Quiet = Color(0xFF5F615A)
internal val Line = Color(0xFFE6DED0)

/** Outfit (SIL Open Font License): friendly geometric sans for all app text. */
private val Outfit = androidx.compose.ui.text.font.FontFamily(
    androidx.compose.ui.text.font.Font(com.ilovepets.app.R.font.outfit_light, FontWeight.Light),
    androidx.compose.ui.text.font.Font(com.ilovepets.app.R.font.outfit_regular, FontWeight.Normal),
    androidx.compose.ui.text.font.Font(com.ilovepets.app.R.font.outfit_medium, FontWeight.Medium),
    androidx.compose.ui.text.font.Font(com.ilovepets.app.R.font.outfit_semibold, FontWeight.SemiBold),
    androidx.compose.ui.text.font.Font(com.ilovepets.app.R.font.outfit_semibold, FontWeight.Bold),
)

private val PetsType = androidx.compose.material3.Typography().run {
    fun androidx.compose.ui.text.TextStyle.o() = copy(fontFamily = Outfit, letterSpacing = letterSpacing * 0.5f)
    copy(
        displayLarge = displayLarge.o(), displayMedium = displayMedium.o(), displaySmall = displaySmall.o(),
        headlineLarge = headlineLarge.o(), headlineMedium = headlineMedium.o(), headlineSmall = headlineSmall.o(),
        titleLarge = titleLarge.o(), titleMedium = titleMedium.o(), titleSmall = titleSmall.o(),
        bodyLarge = bodyLarge.o(), bodyMedium = bodyMedium.o(), bodySmall = bodySmall.o(),
        labelLarge = labelLarge.o(), labelMedium = labelMedium.o(), labelSmall = labelSmall.o(),
    )
}

@Composable
fun PetsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        typography = PetsType,
        colorScheme = lightColorScheme(
            primary = Blue,
            onPrimary = Color.White,
            secondary = Quiet,
            secondaryContainer = SoftBlue,
            onSecondaryContainer = Ink,
            background = Cream,
            onBackground = Ink,
            surface = Cream,
            onSurface = Ink,
            surfaceVariant = SoftYellow,
            onSurfaceVariant = Quiet,
            outline = Line,
        ),
        content = content,
    )
}

@Composable
internal fun Wordmark(size: Int, modifier: Modifier = Modifier) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = Ink)) { append("ı") }
            withStyle(SpanStyle(color = Blue)) { append("love") }
            withStyle(SpanStyle(color = Ink)) { append("pets") }
        },
        modifier = modifier.drawWordmarkHeart(size.dp),
        fontSize = size.sp,
        lineHeight = (size * 1.14).sp,
        fontWeight = FontWeight.Black,
        // The wordmark keeps the heavy system face from the reference design.
        fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
        letterSpacing = (-size * .04).sp,
        maxLines = 1,
    )
}

private fun Modifier.drawWordmarkHeart(fontSize: Dp) = drawBehind {
    val side = fontSize.toPx() * .29f
    translate(left = fontSize.toPx() * -.005f, top = fontSize.toPx() * .02f) {
        drawPath(heartPath(side, side), Yellow)
    }
}

@Composable
internal fun PrimaryButton(label: String, action: () -> Unit, enabled: Boolean = true, arrow: Boolean = false) {
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 0.96f else 1f, spring(dampingRatio = 0.55f, stiffness = 650f), label = "Button press")
    val nudge by animateFloatAsState(if (pressed) 6f else 0f, spring(dampingRatio = 0.5f, stiffness = 500f), label = "Arrow press")
    Button(
        onClick = action,
        enabled = enabled,
        interactionSource = touch,
        modifier = Modifier.graphicsLayer { scaleX = press; scaleY = press }.fillMaxWidth().heightIn(min = 56.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Blue),
        shape = RoundedCornerShape(50),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(label, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            if (arrow) Symbol("arrow", Color.White, Modifier.align(Alignment.CenterEnd).graphicsLayer { translationX = nudge.dp.toPx() }.size(24.dp))
        }
    }
}

@Composable
internal fun Symbol(name: String, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        fun point(x: Float, y: Float) = Offset(x * w, y * h)
        fun line(ax: Float, ay: Float, bx: Float, by: Float) =
            drawLine(color, point(ax, ay), point(bx, by), w * .085f, StrokeCap.Round)
        when (name) {
            "arrow", "back" -> {
                val reverse = name == "back"
                val tip = if (reverse) .24f else .76f
                val end = if (reverse) .57f else .43f
                line(.24f, .50f, .76f, .50f)
                line(end, .20f, tip, .50f)
                line(tip, .50f, end, .80f)
            }
            "cross" -> {
                line(.25f, .25f, .75f, .75f)
                line(.75f, .25f, .25f, .75f)
            }
            "heart" -> drawPath(heartPath(w, h), color)
            "person" -> {
                drawCircle(color, w * .16f, point(.5f, .28f), style = androidx.compose.ui.graphics.drawscope.Stroke(w * .08f))
                drawPath(Path().apply {
                    moveTo(w * .19f, h * .85f)
                    cubicTo(w * .2f, h * .48f, w * .8f, h * .48f, w * .81f, h * .85f)
                }, color, style = androidx.compose.ui.graphics.drawscope.Stroke(w * .08f, cap = StrokeCap.Round))
            }
            "calendar" -> {
                drawRoundRect(
                    color, point(.15f, .22f),
                    androidx.compose.ui.geometry.Size(w * .70f, h * .63f),
                    androidx.compose.ui.geometry.CornerRadius(w * .11f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(w * .075f),
                )
                line(.16f, .41f, .84f, .41f)
                line(.33f, .14f, .33f, .30f)
                line(.67f, .14f, .67f, .30f)
                drawCircle(color, w * .055f, point(.50f, .63f))
            }
            "note" -> {
                drawRoundRect(
                    color, point(.21f, .14f),
                    androidx.compose.ui.geometry.Size(w * .58f, h * .72f),
                    androidx.compose.ui.geometry.CornerRadius(w * .09f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(w * .075f),
                )
                line(.36f, .37f, .64f, .37f)
                line(.36f, .53f, .64f, .53f)
                line(.36f, .69f, .53f, .69f)
            }
            "bowl" -> {
                drawPath(Path().apply {
                    moveTo(w * .14f, h * .47f)
                    lineTo(w * .86f, h * .47f)
                    quadraticTo(w * .74f, h * .81f, w * .60f, h * .81f)
                    lineTo(w * .40f, h * .81f)
                    quadraticTo(w * .26f, h * .81f, w * .14f, h * .47f)
                }, color, style = androidx.compose.ui.graphics.drawscope.Stroke(w * .075f, cap = StrokeCap.Round))
                drawCircle(color, w * .06f, point(.38f, .31f))
                drawCircle(color, w * .06f, point(.60f, .24f))
            }
            "spark" -> {
                drawPath(Path().apply {
                    moveTo(w * .52f, h * .14f)
                    quadraticTo(w * .55f, h * .44f, w * .84f, h * .50f)
                    quadraticTo(w * .55f, h * .55f, w * .52f, h * .85f)
                    quadraticTo(w * .47f, h * .56f, w * .16f, h * .50f)
                    quadraticTo(w * .46f, h * .44f, w * .52f, h * .14f)
                    close()
                }, color)
            }
            "paw" -> {
                listOf(.18f to .40f, .37f to .24f, .63f to .24f, .82f to .40f).forEach { (x, y) ->
                    drawCircle(color, w * .10f, point(x, y))
                }
                drawPath(Path().apply {
                    moveTo(w * .20f, h * .75f)
                    cubicTo(w * .23f, h * .61f, w * .39f, h * .47f, w * .50f, h * .47f)
                    cubicTo(w * .61f, h * .47f, w * .77f, h * .61f, w * .80f, h * .75f)
                    cubicTo(w * .85f, h * .95f, w * .63f, h * .90f, w * .50f, h * .86f)
                    cubicTo(w * .37f, h * .90f, w * .15f, h * .95f, w * .20f, h * .75f)
                }, color)
            }
        }
    }
}

internal fun heartPath(w: Float, h: Float) = Path().apply {
    moveTo(w * .50f, h * .91f)
    cubicTo(w * .34f, h * .77f, w * .05f, h * .56f, w * .05f, h * .33f)
    cubicTo(w * .05f, h * .10f, w * .35f, h * .02f, w * .50f, h * .25f)
    cubicTo(w * .65f, h * .02f, w * .95f, h * .10f, w * .95f, h * .33f)
    cubicTo(w * .95f, h * .56f, w * .66f, h * .77f, w * .50f, h * .91f)
    close()
}
