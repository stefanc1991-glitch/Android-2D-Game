package com.example.mygame

import android.graphics.Canvas

enum class TouchAction { DOWN, MOVE, UP, CANCEL }

/** A touch in game pixels. Each finger keeps its own [finger] number while it is down. */
class Touch(val action: TouchAction, val x: Float, val y: Float, val finger: Int = 0)

/**
 * The visible area in game pixels, which are the big square pixels of the art.
 * It is always at least 180 x 320, whatever the phone's real resolution.
 */
class World {
    var width = 180
    var height = 320
    /** Height of the camera hole or notch at the top of the phone, if there is one. */
    var top = 0
}

/** Texts that are kept when the app is closed. */
interface Store {
    fun read(key: String): String?
    /** Null deletes the text. */
    fun write(key: String, value: String?)
}

/** What a scene can use and ask of the game. */
interface Game {
    val world: World
    val art: Art
    val store: Store
    fun show(scene: Scene)
    fun quit()
}

/** One screen of the game. Everything here runs on the game thread, except [pause]. */
interface Scene {
    /** Advance by [dt] seconds. */
    fun update(dt: Float)
    fun draw(canvas: Canvas)
    fun touch(touch: Touch)
    /** The phone's Back button or gesture. */
    fun back()
    /** The app goes to the background and may not come back. The game thread has stopped. */
    fun pause() {}
}
