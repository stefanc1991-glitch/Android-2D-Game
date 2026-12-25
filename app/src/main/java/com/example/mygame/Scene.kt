package com.example.mygame

import android.graphics.Canvas

enum class TouchAction { DOWN, MOVE, UP, CANCEL }

/** A touch, already converted to world coordinates. */
class Touch(val action: TouchAction, val x: Float, val y: Float)

/**
 * The visible area, in world units. It is always at least 1080 x 1920, whatever
 * the phone's real resolution, so sizes and positions look the same everywhere.
 */
class World {
    var width = 1080f
    var height = 1920f
}

/** What a scene can ask the game to do. */
interface Game {
    val world: World
    fun show(scene: Scene)
    fun quit()
}

/** One screen of the game. Everything here runs on the game thread. */
interface Scene {
    /** Advance by [dt] seconds. */
    fun update(dt: Float)
    fun draw(canvas: Canvas)
    fun touch(touch: Touch)
    /** The phone's Back button or gesture. */
    fun back()
}
