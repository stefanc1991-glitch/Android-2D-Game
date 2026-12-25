package com.example.mygame

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import kotlin.math.sin

class MenuScene(private val game: Game) : Scene {

    private val buttons = listOf(
        Button("Play", Colors.ACCENT, Colors.BACKGROUND) { game.show(PlayScene(game)) },
        Button("Quit", Colors.PANEL, Colors.TEXT) { game.quit() },
    )

    private val ball = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Colors.ACCENT }
    private val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Colors.TEXT
        textSize = 170f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
    }
    private var time = 0f

    override fun update(dt: Float) {
        time += dt
        buttons.forEachIndexed { i, button ->
            button.place(game.world.width / 2, game.world.height * 0.62f + i * 210f, 620f, 160f)
        }
    }

    override fun draw(canvas: Canvas) {
        val centerX = game.world.width / 2
        canvas.drawColor(Colors.BACKGROUND)
        canvas.drawCircle(centerX, game.world.height * 0.22f + sin(time * 2f) * 24f, 90f, ball)
        canvas.drawText("My Game", centerX, game.world.height * 0.42f, title)
        buttons.forEach { it.draw(canvas) }
    }

    override fun touch(touch: Touch) {
        buttons.any { it.touch(touch) }
    }

    override fun back() = game.quit()
}
