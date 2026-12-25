package com.example.mygame

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import java.util.concurrent.ConcurrentLinkedQueue

/** Runs the game loop: handles input, updates the current scene and draws it. */
@SuppressLint("ViewConstructor")
class GameView(context: Context, private val onQuit: () -> Unit) :
    SurfaceView(context), SurfaceHolder.Callback, Game {

    override val world = World()
    private var scene: Scene = MenuScene(this)

    /** Input arrives on the UI thread and is handled on the game thread. */
    private val input = ConcurrentLinkedQueue<() -> Unit>()

    @Volatile private var running = false
    @Volatile private var pixelWidth = 1
    @Volatile private var pixelHeight = 1
    private var thread: Thread? = null
    private var resumed = false
    private var surfaceReady = false

    init {
        holder.addCallback(this)
    }

    override fun show(scene: Scene) {
        this.scene = scene
    }

    override fun quit() = onQuit()

    fun back() {
        input.add { scene.back() }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val action = when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> TouchAction.DOWN
            MotionEvent.ACTION_MOVE -> TouchAction.MOVE
            MotionEvent.ACTION_UP -> TouchAction.UP
            MotionEvent.ACTION_CANCEL -> TouchAction.CANCEL
            else -> return true
        }
        val scale = scale()
        val touch = Touch(action, event.x / scale, event.y / scale)
        input.add { scene.touch(touch) }
        return true
    }

    // The loop runs only while the app is in front and there is a surface to draw on.

    fun resume() {
        resumed = true
        startLoop()
    }

    fun pause() {
        resumed = false
        stopLoop()
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        surfaceReady = true
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        pixelWidth = width
        pixelHeight = height
        startLoop()
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        surfaceReady = false
        stopLoop()
    }

    private fun startLoop() {
        if (running || !resumed || !surfaceReady) return
        running = true
        thread = Thread(::loop, "game").also { it.start() }
    }

    private fun stopLoop() {
        running = false
        thread?.join()
        thread = null
    }

    private fun scale() = minOf(pixelWidth / 1080f, pixelHeight / 1920f)

    private fun loop() {
        var last = System.nanoTime()
        while (running) {
            val now = System.nanoTime()
            // Capped, so a hiccup doesn't make things jump across the screen.
            val dt = ((now - last) / 1e9f).coerceAtMost(0.05f)
            last = now

            val scale = scale()
            world.width = pixelWidth / scale
            world.height = pixelHeight / scale

            while (true) (input.poll() ?: break)()
            scene.update(dt)

            // Waits for the display, which keeps the loop at its refresh rate.
            val canvas = holder.lockHardwareCanvas()
            if (canvas == null) {
                Thread.sleep(16)
                continue
            }
            try {
                canvas.scale(scale, scale)
                scene.draw(canvas)
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }
    }
}
