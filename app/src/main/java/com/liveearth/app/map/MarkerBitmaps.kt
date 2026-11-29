package com.liveearth.app.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap

/**
 * Runtime-drawn marker sprites (white with dark outline so they read on any
 * imagery, per spec §2). 24dp glyphs at 3× for crispness = 72px.
 */
object MarkerBitmaps {

    private const val GLYPH = 72 // px, 24dp @ 3x
    private const val CAMERA_TILE = 96 // 32dp @ 3x

    fun plane(context: Context): Bitmap {
        val size = GLYPH
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            color = Color.WHITE
        }
        val outline = Paint(p).apply { color = Color.argb(220, 10, 14, 22); strokeWidth = 11f }
        return createBitmap(size, size).applyCanvas {
            // Plane pointing UP (north). MapLibre rotates the sprite by heading.
            val path = Path().apply {
                moveTo(36f, 6f)                      // nose
                lineTo(36f, 66f)                     // fuselage
                moveTo(36f, 22f)
                lineTo(10f, 52f)                     // left wing
                moveTo(36f, 22f)
                lineTo(62f, 52f)                     // right wing
                moveTo(36f, 66f)
                lineTo(24f, 56f)                     // left tail
                moveTo(36f, 66f)
                lineTo(48f, 56f)                     // right tail
            }
            drawPath(path, outline)
            drawPath(path, p)
        }
    }

    fun camera(context: Context): Bitmap {
        val size = CAMERA_TILE
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(235, 10, 14, 22) }
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = Color.parseColor("#2FD4C4")
        }
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            strokeCap = Paint.Cap.ROUND
            color = Color.WHITE
        }
        return createBitmap(size, size).applyCanvas {
            drawCircle(size / 2f, size / 2f, size / 2f - 4f, fill)
            drawCircle(size / 2f, size / 2f, size / 2f - 6f, ring)
            // CCTV-ish camera glyph, pointing right
            val path = Path().apply {
                moveTo(28f, 38f)
                lineTo(60f, 30f)
                lineTo(60f, 46f)
                lineTo(28f, 54f)
                close()
                moveTo(28f, 46f)
                lineTo(20f, 62f)
            }
            drawPath(path, body)
        }
    }

    /** Single-pixel placeholder used to satisfy SymbolLayer when a sprite is missing. */
    fun blank(): Bitmap = createBitmap(1, 1).applyCanvas {
        drawColor(Color.TRANSPARENT)
    }
}
