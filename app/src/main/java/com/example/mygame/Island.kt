package com.example.mygame

import kotlin.math.hypot
import kotlin.random.Random

enum class Ground { WATER, SAND, GRASS }

/** What can stand on a tile. The [code] is how it is written in a saved game. */
enum class Thing(val code: Char, val solid: Boolean) {
    NONE('.', false),
    FLOWERS('f', false),
    TALL_GRASS('g', false),
    TREE('T', true),
    STUMP('s', true),
    ROCK('R', true),
    PEBBLES('p', false),
    BERRIES('B', true),
    BARE_BUSH('b', true),
    WALL('W', true),
    CAMPFIRE('C', true),
}

/** The map. The same [seed] always gives the same island. */
class Island(val seed: Int) {
    private val ground = Array(SIZE * SIZE) { Ground.WATER }
    private val things = Array(SIZE * SIZE) { Thing.NONE }
    val startX: Int
    val startY: Int

    init {
        val random = Random(seed)
        shapeLand(random)
        plant(random)
        val beach = (0 until SIZE * SIZE).filter { ground[it] == Ground.SAND }
        val start = beach.maxBy { openTilesAround(it % SIZE, it / SIZE) * SIZE + it / SIZE }
        startX = start % SIZE
        startY = start / SIZE
        for (y in startY - 1..startY + 1) for (x in startX - 1..startX + 1) set(x, y, Thing.NONE)
    }

    fun contains(x: Int, y: Int) = x in 0 until SIZE && y in 0 until SIZE
    fun ground(x: Int, y: Int) = if (contains(x, y)) ground[y * SIZE + x] else Ground.WATER
    fun thing(x: Int, y: Int) = if (contains(x, y)) things[y * SIZE + x] else Thing.NONE

    operator fun set(x: Int, y: Int, thing: Thing) {
        if (contains(x, y)) things[y * SIZE + x] = thing
    }

    fun walkable(x: Int, y: Int) = ground(x, y) != Ground.WATER && !thing(x, y).solid

    fun saveThings() = String(CharArray(things.size) { things[it].code })

    fun loadThings(text: String) {
        require(text.length == things.size)
        for (i in things.indices) things[i] = Thing.entries.first { it.code == text[i] }
    }

    private fun openTilesAround(x: Int, y: Int): Int {
        var open = 0
        for (dy in -2..2) for (dx in -2..2) if (walkable(x + dx, y + dy)) open++
        return open
    }

    private fun shapeLand(random: Random) {
        val noise = Noise(random)
        val height = FloatArray(SIZE * SIZE) {
            val x = it % SIZE
            val y = it / SIZE
            val fromCenter = hypot(x - SIZE / 2f, y - SIZE / 2f) / (SIZE / 2f)
            noise.at(x / 11f, y / 11f) * 0.65f + noise.at(x / 5f + 40, y / 5f + 40) * 0.25f +
                0.55f - fromCenter * fromCenter * 0.95f
        }
        // Only the biggest piece of land stays, so every tile of it can be reached.
        val mainland = biggestArea { height[it] > 0.45f }
        for (i in mainland) ground[i] = if (height[i] > 0.56f) Ground.GRASS else Ground.SAND
        for (i in mainland) {
            if (ground[i] == Ground.GRASS && around(i).any { ground[it] == Ground.WATER }) ground[i] = Ground.SAND
        }
    }

    private fun plant(random: Random) {
        val noise = Noise(random)
        for (i in things.indices) {
            val woods = noise.at(i % SIZE / 6f, i / SIZE / 6f)
            val roll = random.nextFloat()
            things[i] = when (ground[i]) {
                Ground.WATER -> Thing.NONE
                Ground.SAND -> if (roll < 0.03f) Thing.ROCK else Thing.NONE
                Ground.GRASS -> when {
                    roll < (woods - 0.35f) * 0.75f -> Thing.TREE
                    roll > 0.965f -> Thing.BERRIES
                    roll > 0.935f -> Thing.ROCK
                    roll > 0.90f -> Thing.FLOWERS
                    roll > 0.82f -> Thing.TALL_GRASS
                    else -> Thing.NONE
                }
            }
        }
    }

    private fun around(i: Int): List<Int> {
        val x = i % SIZE
        val y = i / SIZE
        return (-1..1).flatMap { dy -> (-1..1).map { dx -> x + dx to y + dy } }
            .filter { contains(it.first, it.second) }
            .map { it.second * SIZE + it.first }
    }

    private fun biggestArea(isLand: (Int) -> Boolean): Set<Int> {
        val seen = BooleanArray(SIZE * SIZE)
        var best = emptySet<Int>()
        for (first in seen.indices) {
            if (seen[first] || !isLand(first)) continue
            val area = LinkedHashSet<Int>()
            val queue = ArrayDeque(listOf(first))
            seen[first] = true
            while (queue.isNotEmpty()) {
                val i = queue.removeFirst()
                area += i
                val x = i % SIZE
                for (next in listOf(i - SIZE, i + SIZE, if (x > 0) i - 1 else -1, if (x < SIZE - 1) i + 1 else -1)) {
                    if (next in seen.indices && !seen[next] && isLand(next)) {
                        seen[next] = true
                        queue += next
                    }
                }
            }
            if (area.size > best.size) best = area
        }
        return best
    }

    /** Smooth random values between 0 and 1. */
    private class Noise(random: Random) {
        private val grid = FloatArray(64 * 64) { random.nextFloat() }

        fun at(x: Float, y: Float): Float {
            val x0 = x.toInt()
            val y0 = y.toInt()
            val fx = smooth(x - x0)
            val fy = smooth(y - y0)
            val top = corner(x0, y0) * (1 - fx) + corner(x0 + 1, y0) * fx
            val bottom = corner(x0, y0 + 1) * (1 - fx) + corner(x0 + 1, y0 + 1) * fx
            return top * (1 - fy) + bottom * fy
        }

        private fun corner(x: Int, y: Int) = grid[(y and 63) * 64 + (x and 63)]
        private fun smooth(t: Float) = t * t * (3 - 2 * t)
    }

    companion object {
        const val SIZE = 64
    }
}
