package com.example.mygame

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader

/** The rows of the font picture. */
enum class Ink { WHITE, GREY, YELLOW }

/** All pictures, plus the text and blue windows that every screen shares. */
class Art(resources: Resources) {
    val ground = load(resources, R.drawable.ground)
    val things = load(resources, R.drawable.things)
    private val font = load(resources, R.drawable.font)
    private val people = mapOf(
        Walker.Kind.HERO to load(resources, R.drawable.hero),
        Walker.Kind.ZOMBIE to load(resources, R.drawable.zombie),
        Walker.Kind.SLIME to load(resources, R.drawable.slime),
        Walker.Kind.RABBIT to load(resources, R.drawable.rabbit),
    )

    private val from = Rect()
    private val to = Rect()
    private val fill = Paint()
    private val letterWidths = IntArray(LETTERS.length) { letter ->
        if (LETTERS[letter] == ' ') 4 else 1 + (0 until CELL).last { x ->
            (0 until LINE).any { y -> font.getPixel(letter * CELL + x, y) ushr 24 != 0 }
        }
    }

    /** Copies the part of [sheet] at ([sx], [sy]) to ([x], [y]). */
    fun part(canvas: Canvas, sheet: Bitmap, sx: Int, sy: Int, w: Int, h: Int, x: Int, y: Int, paint: Paint? = null) {
        from.set(sx, sy, sx + w, sy + h)
        to.set(x, y, x + w, y + h)
        canvas.drawBitmap(sheet, from, to, paint)
    }

    /** Draws a character. [frame] 1 is standing still, 0 and 2 are steps. */
    fun person(canvas: Canvas, kind: Walker.Kind, dir: Dir, frame: Int, x: Int, y: Int, paint: Paint? = null) =
        part(canvas, people.getValue(kind), frame * 16, dir.ordinal * 24, 16, 24, x, y, paint)

    fun textWidth(text: String) = text.sumOf { width(it) }

    fun text(canvas: Canvas, text: String, x: Int, y: Int, ink: Ink = Ink.WHITE) {
        var left = x
        for (c in text) {
            val i = LETTERS.indexOf(c)
            if (i >= 0) part(canvas, font, i * CELL, ink.ordinal * LINE, CELL, LINE, left, y)
            left += width(c)
        }
    }

    fun textCentered(canvas: Canvas, text: String, centerX: Int, y: Int, ink: Ink = Ink.WHITE) =
        text(canvas, text, centerX - textWidth(text) / 2, y, ink)

    fun wrap(text: String, width: Int): List<String> {
        val lines = mutableListOf<String>()
        for (word in text.split(" ")) {
            val longer = if (lines.isEmpty()) word else "${lines.last()} $word"
            if (lines.isEmpty() || textWidth(longer) > width) lines += word else lines[lines.size - 1] = longer
        }
        return lines
    }

    /** The blue window with a light frame. */
    fun window(canvas: Canvas, x: Int, y: Int, w: Int, h: Int) {
        fun box(inset: Int, color: Int) {
            fill.color = color
            // Two overlapping boxes leave out the corner pixels, which makes the window look rounded.
            canvas.drawRect(x + inset + 1f, y + inset + 0f, x + w - inset - 1f, y + h - inset + 0f, fill)
            canvas.drawRect(x + inset + 0f, y + inset + 1f, x + w - inset + 0f, y + h - inset - 1f, fill)
        }
        box(0, 0xFF101430.toInt())
        box(1, 0xFFE8ECF8.toInt())
        box(2, 0xFF8C98C0.toInt())
        fill.shader = LinearGradient(0f, y + 3f, 0f, y + h - 3f, WINDOW_TOP, WINDOW_BOTTOM, Shader.TileMode.CLAMP)
        box(3, 0xFF000000.toInt())
        fill.shader = null
    }

    /** One line of text in a window of its own. */
    fun sign(canvas: Canvas, text: String, centerX: Int, y: Int) {
        val width = textWidth(text) + 18
        window(canvas, centerX - width / 2, y, width, 21)
        textCentered(canvas, text, centerX, y + 6)
    }

    fun bar(canvas: Canvas, x: Int, y: Int, w: Int, part: Float, color: Int) {
        fill.color = 0xFF080C28.toInt()
        canvas.drawRect(x - 1f, y - 1f, x + w + 1f, y + 5f, fill)
        fill.color = color
        val end = x + (w * part.coerceIn(0f, 1f))
        canvas.drawRect(x.toFloat(), y.toFloat(), end, y + 4f, fill)
        fill.color = 0x60FFFFFF
        canvas.drawRect(x.toFloat(), y.toFloat(), end, y + 1f, fill)
    }

    private fun width(c: Char) = LETTERS.indexOf(c).let { if (it < 0) 0 else letterWidths[it] }

    private fun load(resources: Resources, id: Int): Bitmap =
        BitmapFactory.decodeResource(resources, id, BitmapFactory.Options().apply { inScaled = false })

    private companion object {
        /** In the order of the font picture. */
        const val LETTERS =
            " !\"%&'()+,-./:?0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
        const val CELL = 8
        const val LINE = 9
        const val WINDOW_TOP = 0xFF3C58C0.toInt()
        const val WINDOW_BOTTOM = 0xFF141C58.toInt()
    }
}
