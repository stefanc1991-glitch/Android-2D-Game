package com.example.mygame

import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

/** The order matches the rows in the character pictures. */
enum class Dir(val dx: Int, val dy: Int) { UP(0, -1), RIGHT(1, 0), DOWN(0, 1), LEFT(-1, 0) }

/** Someone who walks from tile to tile, as in RPG Maker. */
class Walker(val kind: Kind, var x: Int, var y: Int, var health: Int = kind.health) {
    enum class Kind(val speed: Float, val health: Int, val damage: Int) {
        HERO(4.2f, 100, 0),
        ZOMBIE(2.1f, 6, 12),
        SLIME(1.5f, 3, 6),
        RABBIT(3.4f, 2, 0),
    }

    var dir = Dir.DOWN
    var fromX = x
        private set
    var fromY = y
        private set
    /** 0 at the start of a step, 1 when standing on (x, y). */
    var progress = 1f
        private set
    var steps = 0
        private set
    var wait = 0f
    /** Seconds left of the white flash after a hit. */
    var flash = 0f

    val moving get() = progress < 1f
    val drawX get() = fromX + (x - fromX) * progress
    val drawY get() = fromY + (y - fromY) * progress

    fun stepTo(newX: Int, newY: Int) {
        // Carry over what is left of the last frame, so long walks stay smooth.
        progress = (progress - 1f).coerceIn(0f, 0.5f)
        fromX = x
        fromY = y
        x = newX
        y = newY
        steps++
    }

    fun advance(dt: Float) {
        if (progress < 1f) progress += dt * kind.speed
    }

    fun settle() {
        if (progress > 1f) progress = 1f
        if (progress == 1f) {
            fromX = x
            fromY = y
        }
    }
}

/** Things to make. [build] is set for those that are placed on the map. */
enum class Recipe(val title: String, val wood: Int, val stone: Int, val build: Thing? = null) {
    AXE("Axe", 3, 2),
    SWORD("Sword", 2, 4),
    CAMPFIRE("Campfire", 4, 2, Thing.CAMPFIRE),
    WALL("Wall", 2, 0, Thing.WALL),
}

enum class Food(val title: String, val fills: Int) {
    BERRIES("Berries", 12),
    RAW_MEAT("Raw meat", 10),
    ROAST_MEAT("Roast meat", 45),
}

/** A short text that floats up from a tile. */
class Popup(val text: String, val x: Float, val y: Float, val important: Boolean = false, var age: Float = 0f)

/** The rules of the game. It knows nothing about the screen, so it can be tested alone. */
class Survival(val island: Island, private val random: Random = Random.Default) {
    val hero = Walker(Walker.Kind.HERO, island.startX, island.startY)
    val others = mutableListOf<Walker>()
    val popups = mutableListOf<Popup>()

    var time = 0f
    var hunger = 0f // 0 is full, 100 is starving
    var wood = 0
    var stone = 0
    val food = IntArray(Food.entries.size)
    var hasAxe = false
    var hasSword = false

    /** Seconds left per burning campfire, by tile. */
    val fires = mutableMapOf<Int, Float>()
    /** When something grows back, by tile. */
    private val regrow = mutableMapOf<Int, Float>()
    /** Hits taken by the thing on a tile. */
    private val damage = mutableMapOf<Int, Int>()

    /** Where the hero walks to, set from the controls. */
    var heading: Dir? = null
    /** Seconds left of the current swing, for drawing. */
    var swing = 0f
        private set
    private var cooldown = 0f
    private var starving = 0f
    private var healing = 0f
    private var spawnIn = 2f
    private var messageQueue = ArrayDeque<String>()

    val day get() = (time / DAY_LENGTH).toInt() + 1
    val clock get() = time % DAY_LENGTH
    val isNight get() = clock in NIGHT_START..NIGHT_END
    val dead get() = hero.health <= 0

    /** 0 by day, 1 in the middle of the night. */
    val darkness: Float
        get() = when {
            clock < NIGHT_START - 12f -> 0f
            clock < NIGHT_START -> (clock - NIGHT_START + 12f) / 12f
            clock < NIGHT_END -> 1f
            else -> (DAY_LENGTH - clock) / (DAY_LENGTH - NIGHT_END)
        }

    /** Zombies keep this many tiles away from a fire. They grow bolder over the days. */
    val fireReach get() = (4 - (day + 1) / 2).coerceIn(1, 3)

    fun nextMessage(): String? = messageQueue.removeFirstOrNull()
    fun say(text: String) { messageQueue += text }

    fun update(dt: Float) {
        if (dead) return
        val dayBefore = day
        val nightBefore = isNight
        time += dt
        if (day > dayBefore) say("Day $day. You made it through the night.")
        if (isNight && !nightBefore && day == 1) say("It is getting dark. Something is moving out there...")

        updateNeeds(dt)
        updateFires(dt)
        updateRegrowth()
        updateHero(dt)
        spawnIn -= dt
        if (spawnIn <= 0) {
            spawnIn = 2f
            spawn()
        }
        // A copy, because a hit can remove someone from the list.
        for (other in others.toList()) updateOther(other, dt)
        popups.forEach { it.age += dt }
        popups.removeAll { it.age > 1f }
    }

    // --- The hero -------------------------------------------------------------

    private fun updateNeeds(dt: Float) {
        hunger = (hunger + dt * 100f / SECONDS_TO_STARVE).coerceAtMost(100f)
        if (hunger >= 100f) {
            starving += dt
            if (starving >= 2f) {
                starving = 0f
                hurtHero(3)
            }
        } else if (hunger < 50f && hero.health < 100) {
            healing += dt
            if (healing >= 1.5f) {
                healing = 0f
                hero.health++
            }
        }
    }

    private fun updateHero(dt: Float) {
        cooldown -= dt
        swing -= dt
        hero.flash -= dt
        hero.advance(dt)
        val dir = heading
        if (!hero.moving && dir != null) {
            hero.dir = dir
            val x = hero.x + dir.dx
            val y = hero.y + dir.dy
            if (free(x, y)) hero.stepTo(x, y)
        }
        hero.settle()
    }

    /** The action button: use, gather or hit whatever is in front of the hero. */
    fun act() {
        if (dead || cooldown > 0) return
        cooldown = 0.35f
        val x = hero.x + hero.dir.dx
        val y = hero.y + hero.dir.dy
        val target = others.firstOrNull { (it.x == x && it.y == y) || (it.moving && it.fromX == x && it.fromY == y) }
        if (target != null) {
            swing = SWING_TIME
            hit(target)
            return
        }
        when (island.thing(x, y)) {
            Thing.TREE -> gather(x, y, if (hasAxe) 2 else 4) {
                wood += 3
                popup("+3 wood", x, y)
                change(x, y, Thing.STUMP, growsBackIn = 2 * DAY_LENGTH)
            }
            Thing.STUMP -> gather(x, y, if (hasAxe) 1 else 3) {
                wood += 1
                popup("+1 wood", x, y)
                change(x, y, Thing.NONE)
            }
            Thing.ROCK -> gather(x, y, 4) {
                stone += 2
                popup("+2 stone", x, y)
                change(x, y, Thing.PEBBLES, growsBackIn = 2 * DAY_LENGTH)
            }
            Thing.BERRIES -> {
                food[Food.BERRIES.ordinal] += 3
                popup("+3 berries", x, y)
                change(x, y, Thing.BARE_BUSH, growsBackIn = DAY_LENGTH)
            }
            Thing.WALL -> gather(x, y, 3) {
                wood += 1
                popup("+1 wood", x, y)
                change(x, y, Thing.NONE)
            }
            Thing.CAMPFIRE -> useFire(x, y)
            else -> swing = SWING_TIME
        }
    }

    private fun gather(x: Int, y: Int, hitsNeeded: Int, done: () -> Unit) {
        swing = SWING_TIME
        val i = tile(x, y)
        val hits = (damage[i] ?: 0) + 1
        if (hits < hitsNeeded) {
            damage[i] = hits
        } else {
            done()
        }
    }

    private fun useFire(x: Int, y: Int) {
        val left = fires[tile(x, y)] ?: 0f
        val raw = Food.RAW_MEAT.ordinal
        when {
            left > 0 && food[raw] > 0 -> {
                food[raw]--
                food[Food.ROAST_MEAT.ordinal]++
                popup("+1 roast", x, y)
            }
            left > FIRE_TIME -> popup("Burning well", x, y)
            wood > 0 -> {
                wood--
                fires[tile(x, y)] = left + 25f
                popup("-1 wood", x, y)
            }
            else -> popup("Needs wood", x, y)
        }
    }

    fun eat(what: Food): Boolean {
        if (food[what.ordinal] == 0 || hunger < 1f) return false
        food[what.ordinal]--
        hunger = (hunger - what.fills).coerceAtLeast(0f)
        return true
    }

    fun canMake(recipe: Recipe) = wood >= recipe.wood && stone >= recipe.stone &&
        !(recipe == Recipe.AXE && hasAxe) && !(recipe == Recipe.SWORD && hasSword)

    /** Makes a tool, or places a building in front of the hero. False if that is not possible. */
    fun make(recipe: Recipe): Boolean {
        if (!canMake(recipe)) return false
        val x = hero.x + hero.dir.dx
        val y = hero.y + hero.dir.dy
        if (recipe.build != null) {
            if (!free(x, y)) {
                popup("No room", x, y)
                return false
            }
            change(x, y, recipe.build)
            if (recipe.build == Thing.CAMPFIRE) fires[tile(x, y)] = FIRE_TIME
        }
        wood -= recipe.wood
        stone -= recipe.stone
        if (recipe == Recipe.AXE) hasAxe = true
        if (recipe == Recipe.SWORD) hasSword = true
        return true
    }

    private fun hurtHero(amount: Int) {
        hero.health = (hero.health - amount).coerceAtLeast(0)
        hero.flash = 0.25f
        popups += Popup("-$amount", hero.drawX, hero.drawY - 0.5f, important = true)
    }

    // --- Everyone else --------------------------------------------------------

    private fun hit(target: Walker) {
        val amount = if (hasSword) 3 else 1
        target.health -= amount
        target.flash = 0.2f
        target.wait = max(target.wait, 0.4f)
        popups += Popup("$amount", target.drawX, target.drawY - 0.5f)
        if (target.health > 0) return
        others -= target
        if (target.kind == Walker.Kind.RABBIT) {
            food[Food.RAW_MEAT.ordinal]++
            popup("+1 meat", target.x, target.y)
        }
    }

    private fun updateOther(other: Walker, dt: Float) {
        if (other.health <= 0) return
        other.wait -= dt
        other.flash -= dt
        other.advance(dt)
        if (!other.moving && other.wait <= 0) decide(other)
        other.settle()
    }

    private fun decide(other: Walker) {
        val dx = hero.x - other.x
        val dy = hero.y - other.y
        val distance = abs(dx) + abs(dy)
        if (distance > 24) {
            others -= other
            return
        }
        when (other.kind) {
            Walker.Kind.RABBIT ->
                if (distance <= 3) walk(other, awayFrom(dx, dy)) else wander(other, 0.6f, 2f)
            Walker.Kind.SLIME ->
                if (distance <= 5) chase(other, dx, dy) else wander(other, 0.5f, 1.5f)
            Walker.Kind.ZOMBIE -> when {
                !isNight -> { // daylight burns them
                    other.health--
                    other.flash = 0.2f
                    other.wait = 0.5f
                    if (other.health <= 0) others -= other
                }
                distance <= 14 -> chase(other, dx, dy)
                else -> wander(other, 0.2f, 0.8f)
            }
            Walker.Kind.HERO -> Unit
        }
    }

    private fun chase(other: Walker, dx: Int, dy: Int) {
        if (abs(dx) + abs(dy) == 1) {
            other.dir = Dir.entries.first { it.dx == dx && it.dy == dy }
            other.wait = 1f
            hurtHero(other.kind.damage + (day - 1).coerceAtMost(8))
            return
        }
        val sideways = if (dx > 0) Dir.RIGHT else Dir.LEFT
        val upDown = if (dy > 0) Dir.DOWN else Dir.UP
        val wishes = if (abs(dx) > abs(dy)) listOf(sideways, upDown) else listOf(upDown, sideways)
        for (dir in wishes) {
            if ((if (dir.dx != 0) dx else dy) != 0 && walk(other, listOf(dir))) return
        }
        // Blocked. Zombies tear walls down, the rest looks for a way around.
        val x = other.x + wishes[0].dx
        val y = other.y + wishes[0].dy
        if (other.kind == Walker.Kind.ZOMBIE && island.thing(x, y) == Thing.WALL && !nearFire(x, y)) {
            other.dir = wishes[0]
            other.wait = 1f
            gatherWall(x, y)
        } else {
            wander(other, 0.1f, 0.3f)
        }
    }

    private fun gatherWall(x: Int, y: Int) {
        val i = tile(x, y)
        val hits = (damage[i] ?: 0) + 1
        damage[i] = hits
        popup("Crack!", x, y)
        if (hits >= WALL_STRENGTH) change(x, y, Thing.NONE)
    }

    private fun awayFrom(dx: Int, dy: Int): List<Dir> =
        Dir.entries.shuffled(random).sortedBy { it.dx * dx + it.dy * dy }.take(3)

    private fun wander(other: Walker, minWait: Float, maxWait: Float) {
        walk(other, listOf(Dir.entries.random(random)))
        other.wait = minWait + random.nextFloat() * (maxWait - minWait)
    }

    /** Takes the first step that is possible. */
    private fun walk(other: Walker, wishes: List<Dir>): Boolean {
        for (dir in wishes) {
            val x = other.x + dir.dx
            val y = other.y + dir.dy
            if (!free(x, y)) continue
            if (other.kind == Walker.Kind.ZOMBIE && nearFire(x, y) && !nearFire(other.x, other.y)) continue
            other.dir = dir
            other.stepTo(x, y)
            return true
        }
        return false
    }

    private fun spawn() {
        val zombies = others.count { it.kind == Walker.Kind.ZOMBIE }
        val slimes = others.count { it.kind == Walker.Kind.SLIME }
        val rabbits = others.count { it.kind == Walker.Kind.RABBIT }
        if (isNight && zombies < (1 + day).coerceAtMost(9)) spawn(Walker.Kind.ZOMBIE)
        if (!isNight && slimes < (day + 1).coerceAtMost(4) && time > 30f) spawn(Walker.Kind.SLIME)
        if (!isNight && rabbits < 4) spawn(Walker.Kind.RABBIT)
    }

    private fun spawn(kind: Walker.Kind) {
        repeat(20) {
            val x = hero.x + random.nextInt(-13, 14)
            val y = hero.y + random.nextInt(-16, 17)
            // Just out of sight.
            if (abs(x - hero.x) < 8 && abs(y - hero.y) < 13) return@repeat
            if (island.ground(x, y) != Ground.GRASS || !free(x, y) || nearFire(x, y)) return@repeat
            others += Walker(kind, x, y)
            return
        }
    }

    // --- The map --------------------------------------------------------------

    private fun tile(x: Int, y: Int) = y * Island.SIZE + x

    private fun occupied(x: Int, y: Int) =
        (hero.x == x && hero.y == y) || others.any { it.x == x && it.y == y }

    private fun free(x: Int, y: Int) = island.walkable(x, y) && !occupied(x, y)

    fun nearFire(x: Int, y: Int) = fires.any { (i, left) ->
        left > 0 && max(abs(i % Island.SIZE - x), abs(i / Island.SIZE - y)) <= fireReach
    }

    private fun change(x: Int, y: Int, thing: Thing, growsBackIn: Float? = null) {
        val i = tile(x, y)
        island[x, y] = thing
        damage.remove(i)
        regrow.remove(i)
        fires.remove(i)
        if (growsBackIn != null) regrow[i] = time + growsBackIn
    }

    private fun updateFires(dt: Float) {
        for (i in fires.keys.toList()) {
            val left = fires.getValue(i) - dt
            fires[i] = left.coerceAtLeast(0f)
        }
    }

    private fun updateRegrowth() {
        if (regrow.isEmpty()) return
        for ((i, due) in regrow.toList()) {
            val x = i % Island.SIZE
            val y = i / Island.SIZE
            if (time < due || occupied(x, y)) continue
            when (island.thing(x, y)) {
                Thing.STUMP -> change(x, y, Thing.TREE)
                Thing.PEBBLES -> change(x, y, Thing.ROCK)
                Thing.BARE_BUSH -> change(x, y, Thing.BERRIES)
                else -> regrow.remove(i)
            }
        }
    }

    private fun popup(text: String, x: Int, y: Int) {
        popups += Popup(text, x.toFloat(), y - 0.5f)
    }

    // --- Saving ---------------------------------------------------------------

    fun save(): String = listOf(
        SAVE_VERSION, island.seed, island.saveThings(), hero.x, hero.y, hero.dir.name, hero.health, hunger, time,
        wood, stone, food.joinToString(","), hasAxe, hasSword, write(fires), write(regrow),
    ).joinToString("\n")

    companion object {
        const val DAY_LENGTH = 180f
        const val NIGHT_START = 120f
        const val NIGHT_END = 172f
        const val FIRE_TIME = 60f
        const val SWING_TIME = 0.2f
        private const val SECONDS_TO_STARVE = 240f
        private const val WALL_STRENGTH = 5
        private const val SAVE_VERSION = 1

        private fun write(times: Map<Int, Float>) = times.entries.joinToString(",") { "${it.key}:${it.value}" }

        private fun read(text: String, into: MutableMap<Int, Float>) {
            for (entry in text.split(",").filter { it.isNotEmpty() }) {
                into[entry.substringBefore(":").toInt()] = entry.substringAfter(":").toFloat()
            }
        }

        /** Null if the text is not a game this version can read. */
        fun load(text: String): Survival? = runCatching {
            val lines = text.split("\n")
            require(lines[0].toInt() == SAVE_VERSION)
            val island = Island(lines[1].toInt())
            island.loadThings(lines[2])
            Survival(island).apply {
                hero.x = lines[3].toInt()
                hero.y = lines[4].toInt()
                hero.settle()
                hero.dir = Dir.valueOf(lines[5])
                hero.health = lines[6].toInt()
                hunger = lines[7].toFloat()
                time = lines[8].toFloat()
                wood = lines[9].toInt()
                stone = lines[10].toInt()
                lines[11].split(",").forEachIndexed { i, count -> food[i] = count.toInt() }
                hasAxe = lines[12].toBoolean()
                hasSword = lines[13].toBoolean()
                read(lines[14], fires)
                read(lines[15], regrow)
            }
        }.getOrNull()
    }
}
