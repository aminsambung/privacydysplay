package com.aminsambung.privacydisplay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Shader
import android.view.View

/** View overlay layar penuh: redup, pola piksel, atau jendela baca. */
class PrivacyView(ctx: Context) : View(ctx) {
    var mode = 0
    var dimAlpha = 0.6f
    var gap = 3
    var spotY = 0.35f
    var spotH = 0.25f

    private val paint = Paint()
    private var shader: BitmapShader? = null
    private var shaderGap = -1

    private fun buildShader(g: Int) {
        val bmp = Bitmap.createBitmap(g, g, Bitmap.Config.ARGB_8888)
        for (y in 0 until g) for (x in 0 until g) {
            if ((x + y) % g == 0) bmp.setPixel(x, y, Color.BLACK)
        }
        shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        shaderGap = g
    }

    override fun onDraw(canvas: Canvas) {
        val a = (dimAlpha.coerceIn(0f, 1f) * 255).toInt()
        when (mode) {
            1 -> {
                val g = gap.coerceIn(2, 8)
                if (shader == null || shaderGap != g) buildShader(g)
                canvas.drawColor(Color.argb(a / 4, 0, 0, 0))
                paint.shader = shader
                paint.alpha = a
                canvas.drawPaint(paint)
            }
            2 -> {
                paint.shader = null
                paint.color = Color.argb(a, 0, 0, 0)
                val top = spotY * height
                val bottom = top + spotH * height
                canvas.drawRect(0f, 0f, width.toFloat(), top, paint)
                canvas.drawRect(0f, bottom, width.toFloat(), height.toFloat(), paint)
            }
            else -> canvas.drawColor(Color.argb(a, 0, 0, 0))
        }
    }
}
