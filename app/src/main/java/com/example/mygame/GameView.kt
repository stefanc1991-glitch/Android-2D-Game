package com.example.mygame

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Runs the game loop: handles input, updates the current scene and draws it.
 * Scenes draw on a small picture, which is then enlarged to fill the screen.
 */
@SuppressLint("ViewConstructor")
class GameView(context: Context, private val onQuit: () -> Unit) :
    SurfaceView(context), SurfaceHolder.Callback, Game {

    override val world = World()
    override val art = Art(resources)
    override val store: Store = PhoneStore(context)
    @Volatile private var scene: Scene = MenuScene(this)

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
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> send(TouchAction.DOWN, event, event.actionIndex)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> send(TouchAction.UP, event, event.actionIndex)
            MotionEvent.ACTION_MOVE -> for (i in 0 until event.pointerCount) send(TouchAction.MOVE, event, i)
            MotionEvent.ACTION_CANCEL -> for (i in 0 until event.pointerCount) send(TouchAction.CANCEL, event, i)
        }
        return true
    }

    private fun send(action: TouchAction, event: MotionEvent, index: Int) {
        val scale = scale()
        val touch = Touch(action, event.getX(index) / scale, event.getY(index) / scale, event.getPointerId(index))
        input.add { scene.touch(touch) }
    }

    // The loop runs only while the app is in front and there is a surface to draw on.

    fun resume() {
        resumed = true
        startLoop()
    }

    fun pause() {
        resumed = false
        stopLoop()
        scene.pause()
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

    /** Phone pixels per game pixel. A whole number, so all game pixels are the same size. */
    private fun scale() = minOf(pixelWidth / 180, pixelHeight / 320).coerceAtLeast(1)

    private fun notchHeight() =
        if (Build.VERSION.SDK_INT >= 28) rootWindowInsets?.displayCutout?.safeInsetTop ?: 0 else 0

    private fun loop() {
        val hardEdges = Paint().apply { isFilterBitmap = false }
        val target = RectF()
        var picture = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        var small = Canvas(picture)
        var last = System.nanoTime()
        while (running) {
            val now = System.nanoTime()
            // Capped, so a hiccup doesn't make things jump across the screen.
            val dt = ((now - last) / 1e9f).coerceAtMost(0.05f)
            last = now

            val scale = scale()
            // Rounded up, so the picture always covers the whole screen.
            world.width = (pixelWidth + scale - 1) / scale
            world.height = (pixelHeight + scale - 1) / scale
            world.top = notchHeight() / scale
            if (picture.width != world.width || picture.height != world.height) {
                picture = Bitmap.createBitmap(world.width, world.height, Bitmap.Config.ARGB_8888)
                small = Canvas(picture)
            }

            while (true) (input.poll() ?: break)()
            scene.update(dt)
            scene.draw(small)
            target.set(0f, 0f, world.width * scale.toFloat(), world.height * scale.toFloat())

            // Waits for the display, which keeps the loop at its refresh rate.
            val canvas = holder.lockHardwareCanvas()
            if (canvas == null) {
                Thread.sleep(16)
                continue
            }
            try {
                canvas.drawBitmap(picture, null, target, hardEdges)
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }
    }
}

private class PhoneStore(context: Context) : Store {
    private val prefs = context.getSharedPreferences("game", Context.MODE_PRIVATE)
    override fun read(key: String): String? = prefs.getString(key, null)
    override fun write(key: String, value: String?) = prefs.edit().putString(key, value).apply()
}
