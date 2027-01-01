package com.scamchickenwings.todoapp.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.model.AppStyle
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay

private const val FALL_NANOS = 16_000_000_000L
private const val RECHECK_MS = 1_000L

/**
 * One petal (G12, G13). [x] is where it starts and [drift] how far left it ends, as parts of the width;
 * [start] is how far down it is at time 0, so the petals never fall in a row.
 */
internal class Petal(val x: Float, val start: Float, val drift: Float, val swayDp: Float, val scale: Float, val first: Boolean) {
    /** 0 at the top of the screen, 1 at the bottom. [time] runs from 0 to 1 and then starts again. */
    fun fallen(time: Float): Float = (start + time) % 1f

    fun swayDp(fallen: Float): Float = swayDp * sin(2 * PI * (3 * fallen + start)).toFloat()

    fun turn(fallen: Float): Float = 45f * sin(2 * PI * (2 * fallen + start)).toFloat() + start * 360f
}

internal val Petals = listOf(
    Petal(0.96f, 0.02f, 0.22f, 14f, 0.95f, true),
    Petal(0.80f, 0.13f, 0.15f, 18f, 0.80f, false),
    Petal(0.61f, 0.24f, 0.12f, 16f, 1.00f, true),
    Petal(0.90f, 0.33f, 0.27f, 12f, 0.85f, false),
    Petal(0.44f, 0.43f, 0.10f, 18f, 0.90f, false),
    Petal(0.73f, 0.52f, 0.19f, 15f, 0.80f, true),
    Petal(0.98f, 0.62f, 0.17f, 16f, 1.00f, false),
    Petal(0.29f, 0.70f, 0.12f, 14f, 0.85f, true),
    Petal(0.84f, 0.80f, 0.23f, 17f, 0.90f, true),
    Petal(0.55f, 0.90f, 0.15f, 15f, 0.95f, false),
)

/** The fall, shared by every layer that shows a part of it, so a petal passes from one to the next. */
@Stable
class PetalFall internal constructor(internal val first: Painter, internal val second: Painter) {
    internal var time by mutableFloatStateOf(0f)
    internal var visible by mutableStateOf(false)
}

/** Null when there is nothing to show: the basic style, or not [enabled]. */
@Composable
fun rememberPetalFall(enabled: Boolean): PetalFall? {
    val (first, second) = petalArt(TodoTheme.style) ?: return null
    if (!enabled) return null
    val firstPainter = painterResource(first)
    val secondPainter = painterResource(second)
    val fall = remember(first, second) { PetalFall(firstPainter, secondPainter) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(fall, lifecycle) {
        // Stops while the app is in the background; leaving Today ends it.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val before = (fall.time * FALL_NANOS).toLong()
            var began = -1L
            while (true) {
                // "Remove animations": no petals at all, rather than petals hanging in the air
                fall.visible = currentCoroutineContext()[MotionDurationScale]?.scaleFactor != 0f
                if (fall.visible) {
                    withFrameNanos { now ->
                        if (began < 0) began = now - before
                        fall.time = ((now - began) % FALL_NANOS).toFloat() / FALL_NANOS
                    }
                } else {
                    delay(RECHECK_MS)
                }
            }
        }
    }
    return fall
}

private fun petalArt(style: AppStyle): Pair<Int, Int>? = when (style) {
    AppStyle.BASIC -> null
    AppStyle.TET -> R.drawable.art_tet_petal_mai to R.drawable.art_tet_petal_dao
    AppStyle.SEN -> R.drawable.art_sen_petal_dark to R.drawable.art_sen_petal_light
}

/**
 * A layer of [fall] for behind some content. [screenHeight] is the height petals fall through and
 * [scrolled] how far this layer has moved up in it, both in px and read only while drawing.
 */
@Composable
fun FallingPetals(fall: PetalFall, screenHeight: () -> Int, modifier: Modifier = Modifier, scrolled: () -> Int = { 0 }) {
    Spacer(
        modifier
            .clipToBounds()
            // Its own layer, so a frame redraws the petals and not the text in front of them
            .graphicsLayer()
            .drawBehind {
                if (!fall.visible) return@drawBehind
                val petal = 16.dp.toPx()
                Petals.forEach {
                    val fallen = it.fallen(fall.time)
                    val side = petal * it.scale
                    val x = (it.x - it.drift * fallen) * size.width + it.swayDp(fallen).dp.toPx() - side / 2
                    val y = fallen * (screenHeight() + 2 * petal) - petal + scrolled()
                    if (y < -petal || y > size.height) return@forEach
                    withTransform({
                        translate(x, y)
                        rotate(it.turn(fallen), Offset(side / 2, side / 2))
                    }) {
                        with(if (it.first) fall.first else fall.second) { draw(Size(side, side), alpha = 0.9f) }
                    }
                }
            },
    )
}
