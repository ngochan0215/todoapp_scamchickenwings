package com.scamchickenwings.todoapp.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.model.AppStyle
import com.scamchickenwings.todoapp.ui.theme.Motion
import com.scamchickenwings.todoapp.ui.theme.TodoTheme

// The stickers of the Tết and Sen styles (G12, G13). All of it is decoration, so TalkBack skips it.

/** Above this the header's text needs the room. */
private const val MAX_FONT_SCALE_FOR_CORNER = 1.15f

/** The blossom branch or the lotus at the top right of the Today header; nothing in the basic style. */
@Composable
fun StyleCorner(modifier: Modifier = Modifier) {
    if (LocalDensity.current.fontScale > MAX_FONT_SCALE_FOR_CORNER) return
    when (TodoTheme.style) {
        AppStyle.BASIC -> Unit
        AppStyle.TET -> Image(painterResource(R.drawable.art_tet_branch), null, modifier.size(130.dp, 55.dp))
        AppStyle.SEN -> Image(painterResource(R.drawable.art_sen_corner), null, modifier.size(117.dp, 52.dp))
    }
}

/** Where a sticker sits in the picture, in the units of [ART_WIDTH]. */
private class Placed(@param:DrawableRes val art: Int, val x: Float, val y: Float, val tilt: Float = 0f, val scale: Float = 1f)

private const val ART_WIDTH = 330f
private const val ART_HEIGHT = 168f

private val TetStill = listOf(
    Placed(R.drawable.art_tet_li_xi, 68f, 70f, tilt = -8f),
    Placed(R.drawable.art_tet_banh_chung, 122f, 62f, tilt = 4f),
    Placed(R.drawable.art_tet_banh_tet, 192f, 100f, tilt = -6f, scale = 0.8f),
)
private val TetFireworks = listOf(
    Placed(R.drawable.art_tet_firework, 0f, 8f, scale = 0.9f),
    Placed(R.drawable.art_tet_firework, 243f, 2f, scale = 0.9f),
)
private val SenStill = listOf(
    Placed(R.drawable.art_sen_leaf, 52f, 112f, scale = 1.15f),
    Placed(R.drawable.art_sen_leaf, 182f, 116f),
    Placed(R.drawable.art_sen_pod, 74f, 56f, tilt = -10f),
    Placed(R.drawable.art_sen_bud, 222f, 60f, tilt = 10f, scale = 1.05f),
)
private val SenFlower = Placed(R.drawable.art_sen_flower, 94f, 44f, scale = 1.5f)
private val SenDragonfly = Placed(R.drawable.art_sen_dragonfly, 244f, 2f, tilt = 24f, scale = 0.9f)

/**
 * The picture on "All done" in the Tết and Sen styles. With [celebrate] the fireworks burst, or the lotus
 * opens, once; [onCelebrated] is called as it starts. "Remove animations" makes it instant.
 */
@Composable
fun AllDoneArt(style: AppStyle, celebrate: Boolean, onCelebrated: () -> Unit, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(if (celebrate) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (celebrate) {
            onCelebrated()
            progress.animateTo(1f, tween(Motion.CELEBRATE, easing = LinearEasing))
        }
    }
    val still = if (style == AppStyle.TET) TetStill else SenStill + SenDragonfly
    val moving = if (style == AppStyle.TET) TetFireworks else listOf(SenFlower)
    val stillArt = still.map { it to painterResource(it.art) }
    val movingArt = moving.map { it to painterResource(it.art) }
    Canvas(modifier.widthIn(max = ART_WIDTH.dp).fillMaxWidth().aspectRatio(ART_WIDTH / ART_HEIGHT)) {
        val unit = size.width / ART_WIDTH
        stillArt.forEach { (placed, art) -> draw(placed, art, unit) }
        movingArt.forEachIndexed { index, (placed, art) ->
            if (style == AppStyle.TET) {
                // The second one starts a little later
                val burst = easeOut(((progress.value - index * 0.3f) / 0.7f).coerceIn(0f, 1f))
                draw(placed, art, unit, scaleX = burst, scaleY = burst, pivotY = 0.5f)
            } else {
                val open = easeOut(progress.value)
                draw(placed, art, unit, scaleX = 0.35f + 0.65f * open, scaleY = 0.8f + 0.2f * open, pivotY = 0.85f)
            }
        }
    }
}

private fun easeOut(t: Float): Float = 1f - (1f - t) * (1f - t) * (1f - t)

/** [pivotY] is where growing starts, as a part of the sticker's height; sideways it is the middle. */
private fun DrawScope.draw(
    placed: Placed,
    art: Painter,
    unit: Float,
    scaleX: Float = 1f,
    scaleY: Float = 1f,
    pivotY: Float = 0.5f,
) {
    if (scaleX == 0f) return
    val box = art.intrinsicSize / density * placed.scale * unit
    withTransform({
        translate(placed.x * unit, placed.y * unit)
        rotate(placed.tilt, Offset(box.width / 2, box.height / 2))
        scale(scaleX, scaleY, Offset(box.width / 2, box.height * pivotY))
    }) {
        with(art) { draw(box) }
    }
}
