package com.bonk.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.size
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.unit.ColorProvider
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import com.bonk.R
import kotlin.math.ceil

/*
 * Home screen widgets are drawn by the launcher, which can't load an app's own font. So bonk draws its text as
 * plain masks and lets the launcher tint them, which keeps the font and still follows the wallpaper and dark mode.
 */

private fun paint(context: Context, sizeSp: Int, weight: Int): TextPaint {
    val scale = context.resources.configuration.fontScale.coerceAtMost(1.3f)
    return TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = ResourcesCompat.getFont(context, R.font.google_sans)
        fontVariationSettings = "'wght' $weight"
        textSize = sizeSp * scale * context.resources.displayMetrics.density
    }
}

fun textWidth(context: Context, text: String, sizeSp: Int, weight: Int): Dp =
    (paint(context, sizeSp, weight).measureText(text) / context.resources.displayMetrics.density).dp

@Composable
fun SansText(
    text: String,
    size: Int,
    color: ColorProvider,
    maxWidth: Dp,
    modifier: GlanceModifier = GlanceModifier,
    weight: Int = 400,
    maxLines: Int = 1,
    centered: Boolean = false,
    /** False when a parent already says this out loud. */
    spoken: Boolean = true,
) {
    val context = LocalContext.current
    val density = context.resources.displayMetrics.density
    val paint = paint(context, size, weight)
    val limit = (maxWidth.value * density).toInt().coerceAtLeast(1)
    val width = ceil(paint.measureText(text)).toInt().coerceIn(1, limit)
    val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
        .setMaxLines(maxLines)
        .setEllipsize(TextUtils.TruncateAt.END)
        .setAlignment(if (centered) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
        .setIncludePad(false)
        .build()
    val bitmap = mask(layout.width, layout.height) { layout.draw(it) }
    Image(
        provider = ImageProvider(bitmap),
        contentDescription = if (spoken) text else null,
        modifier = modifier.size((bitmap.width / density).dp, (bitmap.height / density).dp),
        colorFilter = ColorFilter.tint(color),
        contentScale = ContentScale.FillBounds,
    )
}

/** Fills one of Material's shapes. */
@Composable
fun ShapeImage(shape: RoundedPolygon, size: Dp, color: ColorProvider, modifier: GlanceModifier = GlanceModifier) {
    val px = px(size)
    val bitmap = mask(px, px) { it.drawPath(path(shape, px.toFloat()), FILL) }
    Image(ImageProvider(bitmap), null, modifier.size(size), colorFilter = ColorFilter.tint(color))
}

/** The mascot, matching BonkFace in the app. */
@Composable
fun FaceImage(size: Dp, awake: Boolean, color: ColorProvider, ink: ColorProvider, modifier: GlanceModifier = GlanceModifier) {
    val px = px(size)
    val face = mask(px, px) { canvas ->
        val w = px.toFloat()
        val line = Paint(FILL).apply { style = Paint.Style.STROKE; strokeWidth = w * 0.06f; strokeCap = Paint.Cap.ROUND }
        for (x in listOf(0.36f, 0.64f)) {
            if (awake) canvas.drawCircle(w * x, w * 0.44f, w * 0.055f, FILL)
            else canvas.drawArc(RectF(w * (x - 0.07f), w * 0.39f, w * (x + 0.07f), w * 0.49f), 0f, 180f, false, line)
        }
        canvas.drawArc(RectF(w * 0.41f, w * 0.5f, w * 0.59f, w * 0.63f), 20f, 140f, false, line)
    }
    Box(modifier.size(size)) {
        ShapeImage(MaterialShapes.Cookie9Sided, size, color)
        Image(ImageProvider(face), null, GlanceModifier.size(size), colorFilter = ColorFilter.tint(ink))
    }
}

data class Bar(val label: String, val value: Long?, val highlighted: Boolean)

/** Columns with a label under each. A day with no records gets a dot instead of a zero-height bar. */
@Composable
fun BarsImage(
    bars: List<Bar>, size: DpSize, description: String,
    highlight: ColorProvider, base: ColorProvider, text: ColorProvider,
    modifier: GlanceModifier = GlanceModifier,
) {
    val context = LocalContext.current
    val density = context.resources.displayMetrics.density
    val w = px(size.width)
    val h = px(size.height)
    val labels = paint(context, 11, 500).apply { textAlign = Paint.Align.CENTER }
    val labelHeight = labels.textSize * 1.5f
    val slot = w / bars.size.toFloat()
    val barWidth = minOf(slot - 4 * density, 24 * density)
    val top = bars.maxOf { it.value ?: 0 }.coerceAtLeast(1)

    fun columns(highlighted: Boolean) = mask(w, h) { canvas ->
        bars.forEachIndexed { index, bar ->
            if (bar.highlighted != highlighted) return@forEachIndexed
            val x = slot * index + slot / 2
            val floor = h - labelHeight
            if (bar.value == null) {
                canvas.drawCircle(x, floor - 2 * density, 2 * density, FILL)
            } else {
                val height = (floor * bar.value / top).coerceAtLeast(2 * density)
                val radius = minOf(barWidth / 2, 8 * density, height)
                val rect = RectF(x - barWidth / 2, floor - height, x + barWidth / 2, floor)
                canvas.drawPath(
                    Path().apply { addRoundRect(rect, floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f), Path.Direction.CW) }, FILL,
                )
            }
        }
    }

    val names = mask(w, h) { canvas ->
        bars.forEachIndexed { index, bar -> canvas.drawText(bar.label, slot * index + slot / 2, h - labels.descent(), labels) }
    }
    Box(modifier.size(size.width, size.height).semantics { contentDescription = description }) {
        val fill = GlanceModifier.size(size.width, size.height)
        Image(ImageProvider(columns(false)), null, fill, colorFilter = ColorFilter.tint(base))
        Image(ImageProvider(columns(true)), null, fill, colorFilter = ColorFilter.tint(highlight))
        Image(ImageProvider(names), null, fill, colorFilter = ColorFilter.tint(text))
    }
}

@Composable
private fun px(size: Dp): Int = (size.value * LocalContext.current.resources.displayMetrics.density).toInt().coerceAtLeast(1)

private val FILL = Paint(Paint.ANTI_ALIAS_FLAG)

private fun path(shape: RoundedPolygon, size: Float): Path =
    shape.normalized().toPath().apply { transform(Matrix().apply { setScale(size, size) }) }

private fun mask(width: Int, height: Int, draw: (Canvas) -> Unit): Bitmap =
    Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }
