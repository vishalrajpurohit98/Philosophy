package io.github.vishalrajpurohit98.ashvattha.ui

import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.DrawScope
import java.util.concurrent.ConcurrentHashMap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import io.github.vishalrajpurohit98.ashvattha.Art
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.math.max

private val paths = ConcurrentHashMap<String, Path>()
/** Each shape is read once. */
private fun shape(d: String) = paths.getOrPut(d) { PathParser().parsePathString(d).toPath() }
private val colors = ConcurrentHashMap<String, Color>()
fun hex(c: String): Color = colors.getOrPut(c) { Color(android.graphics.Color.parseColor(if (c.length == 4) "#" + c.drop(1).map { "$it$it" }.joinToString("") else c)) }

/** The landscape of a card, darker towards the ground so that white text can be read on it. A wide area shows its middle, or with [low] only the ground. */
fun Modifier.landscape(a: Art, low: Boolean = false) = clipToBounds().drawWithCache {
    val draw = landscape(a, size, low)
    onDrawBehind { draw() }
}

/** The same picture for any drawing surface: the screen, the widget or a shared image. */
fun landscape(a: Art, size: Size, low: Boolean): DrawScope.() -> Unit {
    val s = max(size.width / 100, size.height / 140)
    val dx = (size.width - 100 * s) / 2; val dy = (size.height - 140 * s) * if (low) 1f else .5f
    val box = Size(100f, 140f); val sun = Offset(a.sunX, a.sunY); val glow = hex(a.sun); val deep = hex(a.deep)
    val sky = Brush.verticalGradient(0f to hex(a.sky[0]), .55f to hex(a.sky[1]), 1f to hex(a.sky[2]), startY = 0f, endY = 140f)
    val light = Brush.radialGradient(listOf(glow.copy(alpha = .75f), glow.copy(alpha = 0f)), sun, a.sunR * 3.2f)
    val ground = if (low) Brush.verticalGradient(0f to deep.copy(alpha = .5f), .6f to deep.copy(alpha = .82f), 1f to deep.copy(alpha = .95f), startY = 0f, endY = size.height)
        else Brush.verticalGradient(.34f to deep.copy(alpha = 0f), .62f to deep.copy(alpha = .74f), .82f to deep.copy(alpha = .92f), 1f to deep.copy(alpha = .97f), startY = 0f, endY = size.height)
    val layers = a.layers.map { Triple(shape(it.path), it.color, it.alpha) }
    return {
        withTransform({ translate(dx, dy); scale(s, s, Offset.Zero) }) {
            drawRect(sky, size = box)
            translate(0f, -9f) { // lifted a little, so that the main shape stands clear of the title
                drawCircle(light, a.sunR * 3.2f, sun)
                drawCircle(glow, a.sunR, sun)
                layers.forEach { (p, c, alpha) -> drawPath(p, hex(c), alpha) }
            }
            drawRect(deep, Offset(0f, 132f), Size(100f, 8f))
        }
        drawRect(ground)
    }
}

/** A line symbol or icon, drawn from its path. */
@Composable
fun Glyph(d: String, tint: Color, modifier: Modifier, box: Float = 24f, stroke: Float = 1.8f) = Canvas(modifier) {
    scale(size.minDimension / box, Offset.Zero) { drawPath(shape(d), tint, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
}

object Icons {
    private fun ring(x: Float, y: Float, r: Float) = "M${x - r} ${y}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0Z"
    const val TODAY = "M3 18h18M6 18a6 6 0 0 1 12 0M12 5v3M4 9l2 2M20 9l-2 2"
    const val JOURNEY = "M3 19L9 8l4 6 3-4 5 9Z"
    val EXPLORE = ring(12f, 12f, 9f) + "M15.5 8.5l-2 5-5 2 2-5Z"
    const val CARDS = "M6 6h7a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2ZM9 3h9a2 2 0 0 1 2 2v12"
    const val TREE = "M12 21v-9M12 21C6 21 4 17 4 12c4 0 8 2 8 6M12 17c0-5 3-8 8-8 0 6-3 9-8 9M9 3h6M12 3v5"
    val SETTINGS = "M4 7h9M19 7h1M4 17h1M11 17h9" + ring(16f, 7f, 3f) + ring(8f, 17f, 3f)
    val MUSIC = "M9 18V5l11-2v13" + ring(6f, 18f, 3f) + ring(17f, 16f, 3f)
    const val BACK = "M15 5l-7 7 7 7"
    const val LISTEN = "M4 9v6h4l5 4V5L8 9ZM16.5 9a4 4 0 0 1 0 6M19 6a8 8 0 0 1 0 12"
    const val HEART = "M12 20C2 13 3 5 8 5c2 0 3 1 4 3 1-2 2-3 4-3 5 0 6 8-4 15Z"
    const val MARK = "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18M8 12.4l2.8 2.8 5.2-6"
    const val CHECK = "M5 13l4 4L19 7"
    const val CLOSE = "M6 6l12 12M18 6L6 18"
    const val SEND = "M12 20V5M5 11l7-7 7 7"
    const val STOP = "M7 7h10v10H7Z"
    val SEARCH = ring(11f, 11f, 7f) + "M16 16l5 5"
    const val CHAT = "M4 5h16v11H10l-5 4v-4H4Z"
    const val SHARE = "M12 15V4M8 8l4-4 4 4M5 12v7h14v-7"
    const val READ = "M4 6c3-1 6-1 8 1 2-2 5-2 8-1v13c-3-1-6-1-8 1-2-2-5-2-8-1ZM12 7v13"
    const val BULB = "M9 18h6M10 21h4M9 15c-3-2-4-4-4-6a7 7 0 0 1 14 0c0 2-1 4-4 6Z"
    val MORE = ring(12f, 5f, .7f) + ring(12f, 12f, .7f) + ring(12f, 19f, .7f)
    const val NEXT = "M9 5l7 7-7 7"
}

private val pictures = object : LruCache<String, ImageBitmap>(24 * 1024) { override fun sizeOf(k: String, v: ImageBitmap) = v.width * v.height * 4 / 1024 }

/** A story picture. It is read off the main thread, so that scrolling stays smooth. */
@Composable
fun Scene(name: String, label: String?, modifier: Modifier) {
    val assets = LocalContext.current.assets
    val image by produceState(pictures.get(name), name) {
        if (value == null) value = withContext(Dispatchers.IO) {
            try { assets.open("scenes/$name.webp").use { BitmapFactory.decodeStream(it) }?.asImageBitmap()?.also { pictures.put(name, it) } } catch (e: IOException) { null }
        }
    }
    image?.let { Image(it, label, modifier, contentScale = ContentScale.Crop) } ?: Box(modifier.background(tones.line))
}
