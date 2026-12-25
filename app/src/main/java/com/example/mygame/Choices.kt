package com.example.mygame

import android.graphics.Canvas
import android.graphics.Paint

/** A line in a menu. [note] is shown on the right. A line that is not [enabled] is grey. */
class Choice(val label: String, val note: String = "", val enabled: Boolean = true, val onPick: () -> Unit)

/** A blue window with lines to pick from. */
class Choices(private val art: Art, private val heading: String = "", private val items: () -> List<Choice>) {
    private var x = 0
    private var y = 0
    private var width = 0
    private var pressed = -1
    private val cursor = Paint().apply { color = 0x50FFFFFF }

    val height get() = items().size * LINE + 10 + if (heading.isEmpty()) 0 else LINE

    val bottom get() = y + height

    fun place(x: Int, y: Int, width: Int) {
        this.x = x
        this.y = y
        this.width = width
    }

    fun draw(canvas: Canvas) {
        art.window(canvas, x, y, width, height)
        if (heading.isNotEmpty()) art.text(canvas, heading, x + 8, y + 10, Ink.YELLOW)
        items().forEachIndexed { i, item ->
            val lineY = firstLine() + i * LINE
            if (i == pressed && item.enabled) {
                canvas.drawRect(x + 5f, lineY + 1f, x + width - 5f, lineY + LINE - 1f, cursor)
            }
            val ink = if (item.enabled) Ink.WHITE else Ink.GREY
            art.text(canvas, item.label, x + 9, lineY + 5, ink)
            art.text(canvas, item.note, x + width - 9 - art.textWidth(item.note), lineY + 5, ink)
        }
    }

    fun touch(touch: Touch) {
        val line = lineAt(touch)
        when (touch.action) {
            TouchAction.DOWN -> pressed = line
            // Sliding off the line cancels the press.
            TouchAction.MOVE -> if (line != pressed) pressed = -1
            TouchAction.CANCEL -> pressed = -1
            TouchAction.UP -> {
                val picked = items().getOrNull(pressed)
                val same = line == pressed
                pressed = -1
                if (same && picked != null && picked.enabled) picked.onPick()
            }
        }
    }

    private fun firstLine() = y + 5 + if (heading.isEmpty()) 0 else LINE

    private fun lineAt(touch: Touch): Int {
        if (touch.x < x || touch.x >= x + width || touch.y < firstLine()) return -1
        val line = (touch.y.toInt() - firstLine()) / LINE
        return if (line < items().size) line else -1
    }

    private companion object {
        const val LINE = 18
    }
}
