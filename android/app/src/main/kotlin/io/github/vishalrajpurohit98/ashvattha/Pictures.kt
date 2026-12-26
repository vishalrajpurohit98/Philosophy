package io.github.vishalrajpurohit98.ashvattha

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.FileProvider
import androidx.core.graphics.PathParser
import androidx.core.graphics.withSave
import io.github.vishalrajpurohit98.ashvattha.ui.hex
import io.github.vishalrajpurohit98.ashvattha.ui.landscape
import java.io.File

/** Pictures made outside the screen: for the widget and for sharing. */
object Pictures {
    fun art(card: Card, w: Int, h: Int): Bitmap {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val size = Size(w.toFloat(), h.toFloat())
        val draw = landscape(card.art, size, low = false)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(b.asImageBitmap()), size) { draw() }
        return b
    }

    /** A 4:5 picture, which WhatsApp and Instagram show without cropping. */
    fun poster(c: Context, card: Card): Bitmap {
        val w = 1080; val h = 1350; val pad = 84
        val b = art(card, w, h); val canvas = android.graphics.Canvas(b)
        fun text(s: String, font: Int, size: Float, gap: Float, alpha: Int = 255): StaticLayout {
            val face: Typeface = c.resources.getFont(font)
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face; textSize = size; color = android.graphics.Color.WHITE; this.alpha = alpha }
            return StaticLayout.Builder.obtain(s, 0, s.length, paint, w - pad * 2).setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, gap).setIncludePad(false).build()
        }
        // The verse shrinks until everything fits in the lower two thirds.
        var scale = 1f; var parts: List<StaticLayout>; val space = 34
        do {
            parts = listOf(text(card.original, R.font.tiro, 56f * scale, 1.15f), text(card.meaning, R.font.anek_bold, 62f * scale, 1.02f), text("${card.ref}   ·   Ashvattha", R.font.mukta_medium, 34f, 1f, 220))
            scale -= .06f
        } while (parts.sumOf { it.height + space } > h * .62f && scale > .5f)
        var y = h - pad - parts.sumOf { it.height + space } + space
        val deep = hex(card.art.deep).toArgb() and 0xFFFFFF
        canvas.drawRect(0f, y - 200f, w.toFloat(), h.toFloat(), Paint().apply { shader = LinearGradient(0f, y - 200f, 0f, y + 60f, deep, deep or (0xC8 shl 24), Shader.TileMode.CLAMP) })
        parts.forEach { canvas.save(); canvas.translate(pad.toFloat(), y.toFloat()); it.draw(canvas); canvas.restore(); y += it.height + space }
        return b
    }

    /** One fact on the colours of its topic, in the same shape as a card. */
    fun poster(c: Context, f: Fact, topic: Topic, symbol: String, from: Int, to: Int): Bitmap {
        val w = 1080; val h = 1350; val pad = 90
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val canvas = android.graphics.Canvas(b)
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), from, to, Shader.TileMode.CLAMP) })
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; color = android.graphics.Color.WHITE; alpha = 42 }
        canvas.withSave { translate(w * .42f, h * .5f); scale(16f, 16f); drawPath(PathParser.createPathFromPathData(symbol), line) }
        fun text(s: String, font: Int, size: Float, gap: Float, alpha: Int = 255): StaticLayout {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = c.resources.getFont(font); textSize = size; color = android.graphics.Color.WHITE; this.alpha = alpha }
            return StaticLayout.Builder.obtain(s, 0, s.length, paint, w - pad * 2).setLineSpacing(0f, gap).setIncludePad(false).build()
        }
        val label = text(topic.name, R.font.mukta_medium, 40f, 1f, 235); val name = text("Ashvattha", R.font.mukta_medium, 36f, 1f, 235)
        var scale = 1f; var parts: List<StaticLayout>; val gap = 44; val room = h - pad * 2 - label.height - name.height - 100
        do { parts = listOf(text(f.question, R.font.anek_bold, 84f * scale, .74f), text(f.answer, R.font.mukta_medium, 48f * scale, .92f)); scale -= .05f } while (parts.sumOf { it.height } + gap > room && scale > .4f)
        fun put(t: StaticLayout, y: Int) = canvas.withSave { translate(pad.toFloat(), y.toFloat()); t.draw(this) }
        put(label, pad); put(name, h - pad - name.height)
        var y = pad + label.height + 50 + (room - parts.sumOf { it.height } - gap) / 2
        parts.forEach { put(it, y); y += it.height + gap }
        return b
    }

    fun share(c: Context, card: Card) = send(c, card.title, "Share this card") { poster(c, card) }
    fun share(c: Context, f: Fact, topic: Topic, symbol: String, from: Int, to: Int) = send(c, f.question.take(48), "Share this fact") { poster(c, f, topic, symbol, from, to) }

    /** Makes the picture and returns the phone's share sheet for it. Call it off the main thread. */
    private fun send(c: Context, title: String, prompt: String, picture: () -> Bitmap): Intent {
        val dir = File(c.cacheDir, "share").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val file = File(dir, "${title.lowercase().replace(Regex("[^a-z]+"), "-").trim('-')}.png")
        file.outputStream().use { picture().compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(c, "${c.packageName}.share", file)
        return Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).apply { clipData = ClipData.newRawUri(title, uri) }, prompt)
    }
}
