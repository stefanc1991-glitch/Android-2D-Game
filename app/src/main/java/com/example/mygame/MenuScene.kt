package com.example.mygame

import android.graphics.Canvas
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** The title screen, in front of a slowly passing island. */
class MenuScene(private val game: Game) : Scene {
    private val art = game.art
    private val scenery = Survival(Island(TITLE_ISLAND))
    private val view = IslandView(art, scenery)
    private val saved = game.store.read(SAVE_KEY)?.let { Survival.load(it) }
    private val best = game.store.read(BEST_KEY)?.toIntOrNull() ?: 0

    private val main = Choices(art) {
        listOfNotNull(
            saved?.let { Choice("Continue", "Day ${it.day}") { game.show(PlayScene(game, it)) } },
            Choice("New game") { if (saved == null) start() else startingOver = true },
            Choice("Quit") { game.quit() },
        )
    }
    private val confirm = Choices(art, "Give up your saved game?") {
        listOf(
            Choice("No, keep it") { startingOver = false },
            Choice("Yes, start over") { start() },
        )
    }
    private var startingOver = false
    private val window get() = if (startingOver) confirm else main

    private fun start() {
        val state = Survival(Island(Random.nextInt()))
        state.say("You wake up on the beach of an unknown island.")
        state.say("Stand in front of trees, rocks and berry bushes and press A.")
        state.say("Open your bag to eat and to make things.")
        state.say("Build a campfire before dark. Zombies fear the light.")
        game.show(PlayScene(game, state))
    }

    override fun update(dt: Float) {
        scenery.time += dt
        val width = if (startingOver) 156 else 116
        window.place((game.world.width - width) / 2, game.world.height * 3 / 5, width)
    }

    override fun draw(canvas: Canvas) {
        val middle = Island.SIZE / 2
        val turn = scenery.time * 0.03f
        view.draw(canvas, game.world, middle + cos(turn) * 16, middle + sin(turn) * 14, showHero = false)
        drawTitle(canvas)
        window.draw(canvas)
        if (best > 0) {
            art.sign(canvas, "Best: day $best", game.world.width / 2, window.bottom + 4)
        }
    }

    private fun drawTitle(canvas: Canvas) {
        val centerX = game.world.width / 2
        val y = game.world.height / 5
        art.window(canvas, centerX - 80, y, 160, 62)
        canvas.save()
        canvas.translate(centerX.toFloat(), y + 13f)
        canvas.scale(3f, 3f)
        art.textCentered(canvas, "Castaway", 0, 0, Ink.YELLOW)
        canvas.restore()
        art.textCentered(canvas, "Survive the island", centerX, y + 44)
    }

    override fun touch(touch: Touch) = window.touch(touch)

    override fun back() {
        if (startingOver) startingOver = false else game.quit()
    }

    companion object {
        const val SAVE_KEY = "save"
        const val BEST_KEY = "best"
        private const val TITLE_ISLAND = 7
    }
}
