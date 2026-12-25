package com.example.mygame

import android.graphics.Bitmap
import android.graphics.Canvas
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Plays through the screens without a phone. The pictures land in app/build/screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ScreensTest : Game {
    override val world = World().apply { height = 400 }
    override val art = Art(RuntimeEnvironment.getApplication().resources)
    override val store = object : Store {
        val texts = mutableMapOf<String, String>()
        override fun read(key: String) = texts[key]
        override fun write(key: String, value: String?) {
            if (value == null) texts.remove(key) else texts[key] = value
        }
    }
    private var scene: Scene? = null
    private val picture = Bitmap.createBitmap(world.width, world.height, Bitmap.Config.ARGB_8888)

    override fun show(scene: Scene) { this.scene = scene }
    override fun quit() { scene = null }

    private fun run(seconds: Float) = repeat((seconds * 30).toInt()) { scene!!.update(1 / 30f) }

    private fun tap(x: Int, y: Int) {
        scene!!.touch(Touch(TouchAction.DOWN, x.toFloat(), y.toFloat()))
        run(0.1f)
        scene!!.touch(Touch(TouchAction.UP, x.toFloat(), y.toFloat()))
        run(0.1f)
    }

    private fun shoot(name: String) {
        scene!!.draw(Canvas(picture))
        val file = File("build/screens/$name.png")
        file.parentFile!!.mkdirs()
        val large = Bitmap.createScaledBitmap(picture, world.width * 3, world.height * 3, false)
        file.outputStream().use { large.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun menuToGameAndBack() {
        show(MenuScene(this))
        run(1f)
        shoot("1-title")
        tap(90, 254) // New game
        assertTrue(scene is PlayScene)
        run(2f)
        shoot("2-start")
        tap(106, 370) // Bag
        shoot("3-bag")
        scene!!.back()
        scene!!.back()
        assertTrue(scene is MenuScene)
        assertNotNull(store.read(MenuScene.SAVE_KEY))
        run(0.1f)
        shoot("4-title-with-save")
        tap(90, 272) // New game, although there is a saved one
        shoot("5-start-over")
        scene!!.back()
        tap(90, 254) // Continue
        assertTrue(scene is PlayScene)
    }

    @Test
    fun nightAndDeath() {
        val state = Survival(Island(3), kotlin.random.Random(3))
        val hero = state.hero
        state.wood = 30
        state.stone = 9
        state.make(Recipe.CAMPFIRE)
        for (i in -2..2) state.island[hero.x + i, hero.y - 2] = Thing.WALL
        state.time = Survival.NIGHT_START + 5
        state.others += Walker(Walker.Kind.ZOMBIE, hero.x + 4, hero.y)
        state.others += Walker(Walker.Kind.ZOMBIE, hero.x - 4, hero.y - 1)
        state.others += Walker(Walker.Kind.SLIME, hero.x + 3, hero.y - 3)
        show(PlayScene(this, state))
        run(0.7f)
        shoot("6-night")
        hero.health = 0
        run(1f)
        shoot("7-game-over")
        assertNull(store.read(MenuScene.SAVE_KEY))
        assertNotNull(store.read(MenuScene.BEST_KEY))
    }

    @Test
    fun forestByDay() {
        val state = Survival(Island(3), kotlin.random.Random(3))
        state.time = 40f
        val spot = (0 until Island.SIZE * Island.SIZE).filter { state.island.walkable(it % Island.SIZE, it / Island.SIZE) }
            .maxBy { i ->
                (-5..5).sumOf { dy ->
                    (-5..5).count { dx -> state.island.thing(i % Island.SIZE + dx, i / Island.SIZE + dy) == Thing.TREE }
                }
            }
        state.hero.x = spot % Island.SIZE
        state.hero.y = spot / Island.SIZE
        state.hero.settle()
        show(PlayScene(this, state))
        run(3f)
        shoot("8-forest")
    }
}
