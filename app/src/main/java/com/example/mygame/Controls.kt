package com.example.mygame

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.abs
import kotlin.math.hypot

/** The direction pad and round buttons on the screen. Several fingers can use them at once. */
class Controls(private val world: World, private val art: Art) {
    var direction: Dir? = null
        private set
    var actionHeld = false
        private set
    /** What the small build button shows. Null hides the button. */
    var build: Thing? = null
    var onBag = {}
    var onBuild = {}

    private var padFinger = NONE
    private var actionFinger = NONE

    private val padX get() = 44
    private val padY get() = world.height - 54
    private val actionX get() = world.width - 32
    private val actionY get() = world.height - 46
    private val bagX get() = world.width - 74
    private val bagY get() = world.height - 30
    private val buildX get() = world.width - 24
    private val buildY get() = world.height - 88

    private val back = Paint().apply { color = 0x70101840 }
    private val bright = Paint().apply { color = 0xC0F0F4FF.toInt() }
    private val dim = Paint().apply { color = 0x80C8D4F0.toInt() }
    private val ring = Paint().apply {
        color = 0xB0E8ECF8.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 1f
    }
    private val arrow = Path()

    fun touch(touch: Touch) {
        when (touch.action) {
            TouchAction.DOWN -> when {
                near(touch, actionX, actionY, 23) -> {
                    actionFinger = touch.finger
                    actionHeld = true
                }
                near(touch, bagX, bagY, 18) -> onBag()
                build != null && near(touch, buildX, buildY, 18) -> onBuild()
                touch.x < world.width / 2 && touch.y > world.height * 0.5f -> {
                    padFinger = touch.finger
                    steer(touch)
                }
            }
            TouchAction.MOVE -> if (touch.finger == padFinger) steer(touch)
            TouchAction.UP, TouchAction.CANCEL -> {
                if (touch.finger == padFinger) {
                    padFinger = NONE
                    direction = null
                }
                if (touch.finger == actionFinger) {
                    actionFinger = NONE
                    actionHeld = false
                }
            }
        }
    }

    /** Forgets all fingers, for when another window takes over. */
    fun release() {
        padFinger = NONE
        actionFinger = NONE
        direction = null
        actionHeld = false
    }

    private fun steer(touch: Touch) {
        val dx = touch.x - padX
        val dy = touch.y - padY
        direction = when {
            hypot(dx, dy) < 6 -> null
            abs(dx) > abs(dy) -> if (dx > 0) Dir.RIGHT else Dir.LEFT
            else -> if (dy > 0) Dir.DOWN else Dir.UP
        }
    }

    private fun near(touch: Touch, x: Int, y: Int, radius: Int) = hypot(touch.x - x, touch.y - y) <= radius

    fun draw(canvas: Canvas) {
        circle(canvas, padX, padY, 34)
        for (dir in Dir.entries) {
            val x = padX + dir.dx * 22f
            val y = padY + dir.dy * 22f
            arrow.rewind()
            arrow.moveTo(x + dir.dx * 8, y + dir.dy * 8)
            arrow.lineTo(x - dir.dx * 4 + dir.dy * 8, y - dir.dy * 4 + dir.dx * 8)
            arrow.lineTo(x - dir.dx * 4 - dir.dy * 8, y - dir.dy * 4 - dir.dx * 8)
            arrow.close()
            canvas.drawPath(arrow, if (dir == direction) bright else dim)
        }
        circle(canvas, actionX, actionY, 20)
        if (actionHeld) canvas.drawCircle(actionX.toFloat(), actionY.toFloat(), 17f, dim)
        art.textCentered(canvas, "A", actionX + 1, actionY - 4)
        circle(canvas, bagX, bagY, 14)
        art.textCentered(canvas, "Bag", bagX + 1, bagY - 4)
        val thing = build ?: return
        circle(canvas, buildX, buildY, 14)
        if (thing == Thing.CAMPFIRE) {
            art.part(canvas, art.things, 0, 16, 16, 16, buildX - 8, buildY - 8)
        } else {
            art.part(canvas, art.things, IslandView.column(thing) * 16, 0, 16, 16, buildX - 8, buildY - 8)
        }
    }

    private fun circle(canvas: Canvas, x: Int, y: Int, radius: Int) {
        canvas.drawCircle(x.toFloat(), y.toFloat(), radius.toFloat(), back)
        canvas.drawCircle(x.toFloat(), y.toFloat(), radius.toFloat(), ring)
    }

    private companion object {
        const val NONE = -1
    }
}
