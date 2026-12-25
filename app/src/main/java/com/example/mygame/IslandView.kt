package com.example.mygame

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LightingColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import kotlin.math.max
import kotlin.math.roundToInt

/** Draws the island and everyone on it. */
class IslandView(private val art: Art, private val state: Survival) {
    private val island = state.island
    private val ground = paintGround()

    private val hurt = Paint().apply { colorFilter = LightingColorFilter(0xFFFFFF, 0xA03030) }
    private val hit = Paint().apply { colorFilter = LightingColorFilter(0xFFFFFF, 0x909090) }
    private val slash = Paint().apply {
        color = 0xE0FFFFFF.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val tint = Paint()
    private val lightHole = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }

    /** ([centerX], [centerY]) is the tile in the middle of the picture. */
    fun draw(canvas: Canvas, world: World, centerX: Float, centerY: Float, showHero: Boolean = true) {
        val edge = Island.SIZE * TILE
        val left = (centerX * TILE + TILE / 2 - world.width / 2f).roundToInt().coerceIn(0, max(0, edge - world.width))
        val top = (centerY * TILE + TILE / 2 - world.height / 2f).roundToInt().coerceIn(0, max(0, edge - world.height))

        val wave = (state.time * 2.5f).toInt() % 3
        for (y in top / TILE..(top + world.height) / TILE) for (x in left / TILE..(left + world.width) / TILE) {
            if (island.ground(x, y) != Ground.GRASS) {
                art.part(canvas, art.ground, wave * TILE, 32, TILE, TILE, x * TILE - left, y * TILE - top)
            }
        }
        // Not drawBitmap(ground, x, y), which would rescale it if the phone's display size setting changes.
        art.part(canvas, ground, left, top, world.width, world.height, 0, 0)

        // From top to bottom, so that whatever is nearer covers what is behind it.
        val people = if (showHero) state.others + state.hero else state.others
        val columns = left / TILE - 1..(left + world.width) / TILE + 1
        for (y in top / TILE - 1..(top + world.height) / TILE + 2) {
            for (x in columns) drawThing(canvas, x, y, x * TILE - left, y * TILE - top)
            for (one in people) {
                if (max(one.y, one.fromY) == y) drawPerson(canvas, one, left, top)
            }
        }
        if (showHero && state.swing > 0) drawSwing(canvas, left, top)
        drawDarkness(canvas, world, left, top, showHero)
        for (popup in state.popups) {
            val x = (popup.x * TILE + TILE / 2).toInt() - left
            val y = ((popup.y - popup.age * 0.7f) * TILE).toInt() - top
            art.textCentered(canvas, popup.text, x, y, if (popup.important) Ink.YELLOW else Ink.WHITE)
        }
    }

    private fun drawThing(canvas: Canvas, x: Int, y: Int, px: Int, py: Int) {
        val thing = island.thing(x, y)
        when (thing) {
            Thing.NONE -> Unit
            Thing.TREE -> art.part(canvas, art.things, 96, 16, 32, 40, px - 8, py - 23)
            Thing.CAMPFIRE -> {
                val burning = (state.fires[y * Island.SIZE + x] ?: 0f) > 0
                val frame = if (burning) (state.time * 8).toInt() % 3 else 3
                art.part(canvas, art.things, frame * TILE, 16, TILE, TILE, px, py)
            }
            else -> art.part(canvas, art.things, column(thing) * TILE, 0, TILE, TILE, px, py)
        }
    }

    private fun drawPerson(canvas: Canvas, one: Walker, left: Int, top: Int) {
        val frame = when {
            one.kind == Walker.Kind.SLIME -> if ((state.time * 2.5f).toInt() % 2 == 0) 0 else 1
            one.moving && one.progress < 0.6f -> if (one.steps % 2 == 0) 0 else 2
            else -> 1
        }
        val paint = if (one.flash <= 0) null else if (one === state.hero) hurt else hit
        val x = (one.drawX * TILE).roundToInt() - left
        val y = (one.drawY * TILE).roundToInt() - top
        art.person(canvas, one.kind, one.dir, frame, x, y - 10, paint)
    }

    private fun drawSwing(canvas: Canvas, left: Int, top: Int) {
        val hero = state.hero
        val x = (hero.drawX + hero.dir.dx * 0.6f) * TILE + 8 - left
        val y = (hero.drawY + hero.dir.dy * 0.6f) * TILE + 4 - top
        val middle = when (hero.dir) {
            Dir.RIGHT -> 0f
            Dir.DOWN -> 90f
            Dir.LEFT -> 180f
            Dir.UP -> 270f
        }
        val done = 1 - state.swing / Survival.SWING_TIME
        canvas.drawArc(x - 9, y - 9, x + 9, y + 9, middle - 70 + done * 80, 60f, false, slash)
    }

    private fun drawDarkness(canvas: Canvas, world: World, left: Int, top: Int, showHero: Boolean) {
        if (state.darkness <= 0) return
        val layer = canvas.saveLayer(0f, 0f, world.width.toFloat(), world.height.toFloat(), null)
        tint.color = ((state.darkness * 190).toInt() shl 24) or 0x080C38
        canvas.drawRect(0f, 0f, world.width.toFloat(), world.height.toFloat(), tint)
        val hero = state.hero
        if (showHero) light(canvas, hero.drawX * TILE + 8 - left, hero.drawY * TILE + 2 - top, 34f, 50)
        for ((i, time) in state.fires) {
            if (time <= 0) continue
            // The last seconds of a fire can be seen by its shrinking light.
            val flicker = if ((state.time * 6).toInt() % 2 == 0) 0f else 1.5f
            val radius = (state.fireReach + 1.2f) * TILE * (time / 15f).coerceIn(0.4f, 1f) + flicker
            light(canvas, i % Island.SIZE * TILE + 8f - left, i / Island.SIZE * TILE + 8f - top, radius, 110)
        }
        canvas.restoreToCount(layer)
    }

    /** Three rings, because soft gradients would not fit the style. */
    private fun light(canvas: Canvas, x: Float, y: Float, radius: Float, strength: Int) {
        lightHole.color = strength shl 24
        for (size in listOf(1f, 0.8f, 0.55f)) canvas.drawCircle(x, y, radius * size, lightHole)
    }

    /** The land never changes, so it is painted once. Water stays see-through. */
    private fun paintGround(): Bitmap {
        val picture = Bitmap.createBitmap(Island.SIZE * TILE, Island.SIZE * TILE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(picture)
        for (layer in listOf(Ground.SAND, Ground.GRASS)) {
            for (y in 0 until Island.SIZE) for (x in 0 until Island.SIZE) {
                if (island.ground(x, y) < layer) continue
                if (surrounded(x, y, layer)) {
                    val variant = (x * 7 + y * 13 + x * y) % 4
                    val row = if (layer == Ground.GRASS) 48 else 64
                    art.part(canvas, art.ground, variant * TILE, row, TILE, TILE, x * TILE, y * TILE)
                } else {
                    for (right in 0..1) for (bottom in 0..1) corner(canvas, x, y, right, bottom, layer)
                }
            }
        }
        return picture
    }

    private fun surrounded(x: Int, y: Int, layer: Ground) =
        (-1..1).all { dy -> (-1..1).all { dx -> island.ground(x + dx, y + dy) >= layer } }

    /** Each quarter of a tile picks the edge that fits its three neighbours, like RPG Maker's autotiles. */
    private fun corner(canvas: Canvas, x: Int, y: Int, right: Int, bottom: Int, layer: Ground) {
        val dx = right * 2 - 1
        val dy = bottom * 2 - 1
        val side = island.ground(x + dx, y) >= layer
        val above = island.ground(x, y + dy) >= layer
        val version = when {
            !side && !above -> 3
            !side -> 1
            !above -> 2
            island.ground(x + dx, y + dy) < layer -> 4
            else -> 0
        }
        val row = if (layer == Ground.GRASS) 0 else TILE
        val half = TILE / 2
        art.part(
            canvas, art.ground, version * TILE + right * half, row + bottom * half, half, half,
            x * TILE + right * half, y * TILE + bottom * half,
        )
    }

    companion object {
        const val TILE = 16

        /** Where a thing is in the first row of the picture. */
        fun column(thing: Thing) = when (thing) {
            Thing.BERRIES -> 0
            Thing.BARE_BUSH -> 1
            Thing.ROCK -> 2
            Thing.PEBBLES -> 3
            Thing.STUMP -> 4
            Thing.WALL -> 5
            Thing.FLOWERS -> 6
            Thing.TALL_GRASS -> 7
            else -> error("$thing is drawn separately")
        }
    }
}
