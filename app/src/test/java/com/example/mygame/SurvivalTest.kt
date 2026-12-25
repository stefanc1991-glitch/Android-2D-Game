package com.example.mygame

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SurvivalTest {
    private val state = Survival(Island(1), Random(1))
    private val x = state.hero.x
    private val y = state.hero.y

    /** Runs the game, but keeps the hero alive and alone. */
    private fun waitAlone(seconds: Float) = repeat((seconds * 20).toInt()) {
        state.others.clear()
        state.hunger = 0f
        state.update(0.05f)
    }

    private fun run(seconds: Float) = repeat((seconds * 20).toInt()) { state.update(0.05f) }

    private fun actTimes(times: Int) = repeat(times) {
        state.act()
        waitAlone(0.4f)
    }

    @Test
    fun everyIslandHasRoomAndSupplies() {
        for (seed in 0 until 200) {
            val island = Island(seed)
            assertTrue("start of $seed", island.walkable(island.startX, island.startY))
            val all = (0 until Island.SIZE * Island.SIZE).map { island.thing(it % Island.SIZE, it / Island.SIZE) }
            assertTrue("trees on $seed: ${all.count { it == Thing.TREE }}", all.count { it == Thing.TREE } >= 60)
            assertTrue("rocks on $seed", all.count { it == Thing.ROCK } >= 15)
            assertTrue("berries on $seed", all.count { it == Thing.BERRIES } >= 12)
        }
    }

    @Test
    fun heroWalksAndIsStoppedByTrees() {
        state.heading = Dir.RIGHT
        state.island[x + 2, y] = Thing.TREE
        waitAlone(2f)
        assertEquals(x + 1, state.hero.x)
        assertFalse(state.hero.moving)
    }

    @Test
    fun treeGivesWoodAndGrowsBack() {
        state.island[x, y + 1] = Thing.TREE
        actTimes(4)
        assertEquals(3, state.wood)
        assertEquals(Thing.STUMP, state.island.thing(x, y + 1))
        waitAlone(2 * Survival.DAY_LENGTH)
        assertEquals(Thing.TREE, state.island.thing(x, y + 1))
    }

    @Test
    fun axeCostsMaterialAndChopsFaster() {
        assertFalse(state.make(Recipe.AXE))
        state.wood = 3
        state.stone = 2
        assertTrue(state.make(Recipe.AXE))
        assertEquals(0, state.wood)
        assertFalse(state.canMake(Recipe.AXE))
        state.island[x, y + 1] = Thing.TREE
        actTimes(2)
        assertEquals(3, state.wood)
    }

    @Test
    fun buildingNeedsAFreeTile() {
        state.wood = 4
        state.island[x, y + 1] = Thing.ROCK
        assertFalse(state.make(Recipe.WALL))
        assertEquals(4, state.wood)
        state.island[x, y + 1] = Thing.NONE
        assertTrue(state.make(Recipe.WALL))
        assertEquals(Thing.WALL, state.island.thing(x, y + 1))
    }

    @Test
    fun fireRoastsMeatAndBurnsOut() {
        state.wood = 4
        state.stone = 2
        state.food[Food.RAW_MEAT.ordinal] = 1
        assertTrue(state.make(Recipe.CAMPFIRE))
        state.act()
        assertEquals(1, state.food[Food.ROAST_MEAT.ordinal])
        assertTrue(state.nearFire(x, y))
        waitAlone(Survival.FIRE_TIME + 1)
        assertFalse(state.nearFire(x, y))
    }

    @Test
    fun starvingKills() {
        repeat(20 * 600) {
            state.others.clear()
            state.update(0.05f)
        }
        assertTrue(state.dead)
    }

    @Test
    fun zombieAttacksAtNightButNotNextToAFire() {
        state.time = Survival.NIGHT_START + 1
        state.others += Walker(Walker.Kind.ZOMBIE, x + 1, y)
        run(1f)
        assertTrue(state.hero.health < 100)

        val safe = Survival(Island(1), Random(1))
        safe.time = Survival.NIGHT_START + 1
        safe.wood = 4
        safe.stone = 2
        assertTrue(safe.make(Recipe.CAMPFIRE))
        safe.others += Walker(Walker.Kind.ZOMBIE, x + 6, y)
        repeat(20 * 45) { safe.update(0.05f) }
        assertEquals(100, safe.hero.health)
    }

    @Test
    fun zombiesDieInDaylightAndRabbitsGiveMeat() {
        state.others += Walker(Walker.Kind.ZOMBIE, x + 6, y)
        run(6f)
        assertTrue(state.others.none { it.kind == Walker.Kind.ZOMBIE })

        state.others.clear()
        state.others += Walker(Walker.Kind.RABBIT, x, y + 1, health = 1)
        state.act()
        assertEquals(1, state.food[Food.RAW_MEAT.ordinal])
    }

    @Test
    fun savedGameComesBackTheSame() {
        state.wood = 7
        state.stone = 5
        state.food[Food.BERRIES.ordinal] = 4
        state.make(Recipe.CAMPFIRE)
        state.heading = Dir.LEFT
        waitAlone(3.1f)
        val text = state.save()
        val loaded = Survival.load(text)
        assertNotNull(loaded)
        assertEquals(text, loaded!!.save())
        assertNull(Survival.load("broken"))
    }
}
