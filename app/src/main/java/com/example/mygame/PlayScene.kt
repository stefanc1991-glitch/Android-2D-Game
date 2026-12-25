package com.example.mygame

import android.graphics.Canvas

/** The game itself: joins the rules, the picture, the controls and the windows. */
class PlayScene(private val game: Game, private val state: Survival) : Scene {
    private val art = game.art
    private val view = IslandView(art, state)
    private val controls = Controls(game.world, art)
    private var bagOpen = false
    private var lastBuilt: Recipe? = null

    private var message: List<String> = emptyList()
    private var messageAge = 0f
    private var gameOverFor = 0f

    private val bag = Choices(art, "Bag") {
        val foods = Food.entries.map { food ->
            val count = state.food[food.ordinal]
            Choice("Eat ${food.title.lowercase()}", "$count", enabled = count > 0) { state.eat(food) }
        }
        val recipes = Recipe.entries.map { recipe ->
            val owned = recipe == Recipe.AXE && state.hasAxe || recipe == Recipe.SWORD && state.hasSword
            Choice(recipe.title, if (owned) "Done" else price(recipe), state.canMake(recipe)) {
                make(recipe)
            }
        }
        foods + recipes + Choice("Close") { bagOpen = false } + Choice("Save and leave") { leave() }
    }
    private val gameOver = Choices(art, "You did not make it.") {
        listOf(Choice("Back to the title") { game.show(MenuScene(game)) })
    }

    init {
        controls.onBag = {
            controls.release()
            bagOpen = true
        }
        controls.onBuild = { lastBuilt?.let { make(it) } }
    }

    private fun price(recipe: Recipe) =
        if (recipe.stone == 0) "${recipe.wood} wood" else "${recipe.wood} wood ${recipe.stone} stone"

    private fun make(recipe: Recipe) {
        val made = state.make(recipe)
        if (recipe.build == null) {
            if (made) state.say("You made a new ${recipe.title.lowercase()}!")
            return
        }
        // The hero has to see where it goes, so placing something closes the bag.
        bagOpen = false
        lastBuilt = recipe
        controls.build = recipe.build
    }

    override fun update(dt: Float) {
        val world = game.world
        bag.place(6, (world.height - bag.height) / 2 + 12, world.width - 12)
        gameOver.place(world.width / 2 - 70, world.height / 2 - 20, 140)
        if (state.dead) {
            if (gameOverFor == 0f) finish()
            gameOverFor += dt
            return
        }
        if (bagOpen) return
        state.heading = controls.direction
        if (controls.actionHeld) state.act()
        state.update(dt)

        messageAge += dt
        if (message.isEmpty() || messageAge > MESSAGE_TIME) {
            message = state.nextMessage()?.let { art.wrap(it, world.width - 28) } ?: emptyList()
            messageAge = 0f
        }
    }

    private fun finish() {
        val best = game.store.read(MenuScene.BEST_KEY)?.toIntOrNull() ?: 0
        if (state.day > best) game.store.write(MenuScene.BEST_KEY, "${state.day}")
        game.store.write(MenuScene.SAVE_KEY, null)
        controls.release()
    }

    override fun draw(canvas: Canvas) {
        view.draw(canvas, game.world, state.hero.drawX, state.hero.drawY)
        drawStatus(canvas)
        when {
            state.dead -> {
                gameOver.draw(canvas)
                art.sign(canvas, "You reached day ${state.day}", game.world.width / 2, gameOver.bottom + 4)
            }
            bagOpen -> bag.draw(canvas)
            else -> {
                controls.draw(canvas)
                drawMessage(canvas)
            }
        }
    }

    private fun drawStatus(canvas: Canvas) {
        val y = game.world.top + 3
        val width = game.world.width
        art.window(canvas, 3, y, width - 6, STATUS_HEIGHT)
        art.text(canvas, "Health", 10, y + 7)
        art.bar(canvas, 46, y + 9, 36, state.hero.health / 100f, 0xFFE04848.toInt())
        art.text(canvas, "Food", 10, y + 19)
        art.bar(canvas, 46, y + 21, 36, 1 - state.hunger / 100f, 0xFFF0A030.toInt())
        art.text(canvas, "Wood ${state.wood}", 89, y + 7)
        art.text(canvas, "Stone ${state.stone}", 89, y + 19)
        val day = "Day ${state.day}"
        art.text(canvas, day, width - 10 - art.textWidth(day), y + 7, Ink.YELLOW)
        val part = if (state.isNight) "Night" else if (state.darkness > 0) "Dusk" else ""
        art.text(canvas, part, width - 10 - art.textWidth(part), y + 19)
    }

    private fun drawMessage(canvas: Canvas) {
        if (message.isEmpty()) return
        val y = game.world.top + STATUS_HEIGHT + 6
        art.window(canvas, 3, y, game.world.width - 6, 14 + message.size * 11)
        // The letters appear one after the other.
        var letters = (messageAge * 45).toInt()
        message.forEachIndexed { i, line ->
            art.text(canvas, line.take(letters), 11, y + 7 + i * 11)
            letters = (letters - line.length).coerceAtLeast(0)
        }
    }

    override fun touch(touch: Touch) = when {
        // A short wait, so that a hectic tap does not close the window at once.
        state.dead -> if (gameOverFor > 0.8f) gameOver.touch(touch) else Unit
        bagOpen -> bag.touch(touch)
        else -> controls.touch(touch)
    }

    override fun back() {
        if (bagOpen) bagOpen = false else leave()
    }

    private fun leave() {
        save()
        game.show(MenuScene(game))
    }

    private fun save() {
        if (!state.dead) game.store.write(MenuScene.SAVE_KEY, state.save())
    }

    override fun pause() {
        controls.release()
        bagOpen = !state.dead // so that nothing attacks right after coming back
        save()
    }

    private companion object {
        const val STATUS_HEIGHT = 34
        const val MESSAGE_TIME = 4.5f
    }
}
