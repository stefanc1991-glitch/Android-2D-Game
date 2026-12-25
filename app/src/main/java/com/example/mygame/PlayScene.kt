package com.example.mygame

import android.graphics.Canvas
import android.graphics.Paint
import kotlin.math.exp

/** Placeholder gameplay: a ball that follows your finger. Build the real game here. */
class PlayScene(private val game: Game) : Scene {

    private val menuButton = Button("Menu", Colors.PANEL, Colors.TEXT, textSize = 44f) { back() }

    private val ball = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Colors.ACCENT }
    private val hint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Colors.TEXT
        textSize = 48f
        textAlign = Paint.Align.CENTER
    }

    private var x = game.world.width / 2
    private var y = game.world.height / 2
    private var targetX = x
    private var targetY = y

    override fun update(dt: Float) {
        menuButton.place(170f, 200f, 220f, 100f)
        // Glide towards the finger at the same speed on every refresh rate.
        val step = 1 - exp(-12f * dt)
        x += (targetX - x) * step
        y += (targetY - y) * step
    }

    override fun draw(canvas: Canvas) {
        canvas.drawColor(Colors.BACKGROUND)
        canvas.drawText("Drag to move the ball", game.world.width / 2, game.world.height - 200f, hint)
        canvas.drawCircle(x, y, 80f, ball)
        menuButton.draw(canvas)
    }

    override fun touch(touch: Touch) {
        if (menuButton.touch(touch)) return
        if (touch.action == TouchAction.DOWN || touch.action == TouchAction.MOVE) {
            targetX = touch.x
            targetY = touch.y
        }
    }

    override fun back() = game.show(MenuScene(game))
}
