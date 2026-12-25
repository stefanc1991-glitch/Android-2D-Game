package com.example.mygame

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface

class Button(
    private val label: String,
    private val color: Int,
    private val textColor: Int,
    private val textSize: Float = 64f,
    private val onClick: () -> Unit,
) {
    private val rect = RectF()
    private var pressed = false
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }

    fun place(centerX: Float, centerY: Float, width: Float, height: Float) {
        rect.set(centerX - width / 2, centerY - height / 2, centerX + width / 2, centerY + height / 2)
    }

    /** Returns true if the touch belongs to this button. */
    fun touch(touch: Touch): Boolean {
        val inside = rect.contains(touch.x, touch.y)
        when (touch.action) {
            TouchAction.DOWN -> {
                pressed = inside
                return inside
            }
            TouchAction.MOVE -> {
                // Sliding off the button cancels the press.
                if (pressed && !inside) {
                    pressed = false
                    return true
                }
                return pressed
            }
            TouchAction.UP, TouchAction.CANCEL -> {
                val wasPressed = pressed
                pressed = false
                if (wasPressed && inside && touch.action == TouchAction.UP) onClick()
                return wasPressed
            }
        }
    }

    fun draw(canvas: Canvas) {
        canvas.save()
        if (pressed) canvas.scale(0.95f, 0.95f, rect.centerX(), rect.centerY())
        paint.color = color
        canvas.drawRoundRect(rect, rect.height() / 2, rect.height() / 2, paint)
        paint.color = textColor
        paint.textSize = textSize
        canvas.drawText(label, rect.centerX(), rect.centerY() - (paint.ascent() + paint.descent()) / 2, paint)
        canvas.restore()
    }
}
