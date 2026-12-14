package com.zanqy.stickerstudio.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.ceil

/** Bayangan offset keras ala stiker: bukan blur, tapi blok tinta bergeser. */
fun Modifier.hardShadow(
    offset: Dp = 4.dp,
    color: Color = Ink,
    corner: Dp = 20.dp
) = drawBehind {
    val o = offset.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(o, o),
        size = Size(size.width, size.height),
        cornerRadius = CornerRadius(corner.toPx(), corner.toPx())
    )
}

/** Kartu kertas dengan garis tinta dan bayangan offset. */
fun Modifier.inkCard(
    shape: Shape = RoundedCornerShape(20.dp),
    background: Color = Color(0xFFFFFBF2),
    border: Dp = 2.dp,
    shadow: Dp = 4.dp
): Modifier = this
    .hardShadow(offset = shadow, corner = 20.dp)
    .clip(shape)
    .background(background, shape)
    .border(border, Ink, shape)

/** Efek tekan: mengecil sedikit lalu memantul. */
@Composable
fun Modifier.pressScale(pressedScale: Float = 0.96f): Modifier {
    val source = androidx.compose.runtime.remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "press"
    )
    return this
        .scale(scale)
        .then(Modifier)
}

@Composable
fun ChunkyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    background: Color = Coral,
    content: Color = Color.White,
    enabled: Boolean = true,
    border: Boolean = true
) {
    val source = androidx.compose.runtime.remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "press"
    )
    val shape = RoundedCornerShape(16.dp)
    val bg = if (enabled) background else Color(0xFFD8CDBA)
    val fg = if (enabled) content else Color(0xFF8A7F6D)
    Row(
        modifier = modifier
            .scale(scale)
            .then(if (border && enabled) Modifier.hardShadow(offset = 3.dp, corner = 16.dp) else Modifier)
            .clip(shape)
            .background(bg, shape)
            .then(if (border) Modifier.border(2.dp, Ink, shape) else Modifier)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = source,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
        }
        if (icon != null) {
            Box(Modifier.size(7.dp))
        }
        Text(text, color = fg, style = MaterialTheme.typography.labelLarge, fontSize = 15.sp)
    }
}

@Composable
fun Tag(
    text: String,
    modifier: Modifier = Modifier,
    background: Color = Lime,
    color: Color = Ink,
    rotation: Float = 0f
) {
    Text(
        text = text.uppercase(),
        color = color,
        style = MaterialTheme.typography.labelSmall,
        modifier = modifier
            .rotate(rotation)
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            .border(1.5.dp, Ink, RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 4.dp)
    )
}

@Composable
fun DotGrid(
    modifier: Modifier = Modifier,
    color: Color = Color(0x221B1610),
    step: Dp = 22.dp
) {
    Canvas(modifier) {
        val s = step.toPx()
        val cols = ceil(size.width / s).toInt()
        val rows = ceil(size.height / s).toInt()
        for (r in 0..rows) {
            for (c in 0..cols) {
                drawCircle(color = color, radius = 1.6f, center = Offset(c * s, r * s))
            }
        }
    }
}

@Composable
fun CheckerBoard(modifier: Modifier = Modifier, cell: Dp = 9.dp) {
    val light = Color(0xFFFFFDF8)
    val dark = Color(0xFFE9DFC9)
    Canvas(modifier = modifier) {
        val c = cell.toPx()
        val cols = ceil(size.width / c).toInt()
        val rows = ceil(size.height / c).toInt()
        for (r in 0 until rows) {
            for (col in 0 until cols) {
                drawRect(
                    color = if ((r + col) % 2 == 0) light else dark,
                    topLeft = Offset(col * c, r * c),
                    size = Size(c, c)
                )
            }
        }
    }
}

@Composable
fun StickerThumb(file: File?, modifier: Modifier = Modifier, pad: Dp = 6.dp) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = file?.path, key2 = file?.lastModified()) {
        value = if (file != null && file.exists()) withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = 2 })?.asImageBitmap()
        } else null
    }
    Box(modifier = modifier.clip(RoundedCornerShape(14.dp))) {
        CheckerBoard(Modifier.matchParentSize())
        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.matchParentSize().padding(pad)
            )
        }
    }
}
