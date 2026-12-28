package com.garminwidget.app.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.Typeface

object RingBitmapRenderer {

    fun render(spec: RingRenderSpec, sizePx: Int = 128): Bitmap {
        val mutable = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(mutable)
        if (spec.style == RingStyle.STATUS_BADGE) {
            drawStatusBadge(canvas, spec, sizePx)
        } else {
            drawProgressRing(canvas, spec, sizePx)
        }
        val immutable = mutable.copy(Bitmap.Config.ARGB_8888, false)
        mutable.recycle()
        return immutable
    }

    private fun drawProgressRing(canvas: Canvas, spec: RingRenderSpec, sizePx: Int) {
        val strokeWidth = sizePx * 0.088f
        val inset = strokeWidth * 0.65f
        val oval = RectF(inset, inset, sizePx - inset, sizePx - inset)
        val cx = sizePx / 2f
        val cy = sizePx / 2f

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            strokeCap = Paint.Cap.ROUND
            color = WidgetColors.TRACK
        }
        canvas.drawArc(oval, spec.startAngleDeg, spec.maxSweepDeg, false, trackPaint)

        if (spec.hasData && spec.progress > 0f) {
            val sweep = (spec.maxSweepDeg * spec.progress.coerceIn(0f, 1f)).coerceAtLeast(3f)
            val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
                strokeCap = Paint.Cap.ROUND
                if (spec.style == RingStyle.FULL_GRADIENT &&
                    spec.gradientStartArgb != null &&
                    spec.gradientEndArgb != null
                ) {
                    val shader = SweepGradient(
                        cx,
                        cy,
                        intArrayOf(
                            spec.gradientEndArgb,
                            spec.gradientEndArgb,
                            spec.gradientStartArgb,
                            spec.gradientStartArgb
                        ),
                        floatArrayOf(0f, 0.42f, 0.72f, 1f)
                    )
                    val matrix = Matrix().apply { setRotate(-90f, cx, cy) }
                    shader.setLocalMatrix(matrix)
                    this.shader = shader
                } else {
                    color = spec.primaryColorArgb
                }
            }
            canvas.drawArc(oval, spec.startAngleDeg, sweep, false, progressPaint)
        }

        val textLength = spec.centerText.length
        val textSizeRatio = when {
            textLength <= 2 -> 0.30f
            textLength == 3 -> 0.25f
            textLength == 4 -> 0.21f
            else -> 0.185f
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (spec.hasData) WidgetColors.TEXT_PRIMARY else WidgetColors.TEXT_SECONDARY
            textAlign = Paint.Align.CENTER
            textSize = sizePx * textSizeRatio
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            fontFeatureSettings = "tnum"
        }
        val fm = textPaint.fontMetrics
        val baselineY = cy - (fm.ascent + fm.descent) / 2f
        canvas.drawText(spec.centerText, cx, baselineY, textPaint)
    }

    private fun drawStatusBadge(canvas: Canvas, spec: RingRenderSpec, sizePx: Int) {
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val radius = sizePx * 0.36f

        val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = spec.primaryColorArgb
        }
        canvas.drawCircle(cx, cy, radius, circlePaint)

        val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.075f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = WidgetColors.OUTER_SURFACE
        }

        when (spec.badgeGlyph ?: BadgeGlyph.DASH) {
            BadgeGlyph.CHECK -> {
                val path = Path().apply {
                    moveTo(cx - radius * 0.42f, cy + radius * 0.02f)
                    lineTo(cx - radius * 0.10f, cy + radius * 0.34f)
                    lineTo(cx + radius * 0.44f, cy - radius * 0.30f)
                }
                canvas.drawPath(path, glyphPaint)
            }

            BadgeGlyph.EXCLAMATION -> {
                canvas.drawLine(cx, cy - radius * 0.38f, cx, cy + radius * 0.08f, glyphPaint)
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = WidgetColors.OUTER_SURFACE
                }
                canvas.drawCircle(cx, cy + radius * 0.34f, sizePx * 0.042f, dotPaint)
            }

            BadgeGlyph.DOWN_ARROW -> {
                canvas.drawLine(cx, cy - radius * 0.38f, cx, cy + radius * 0.32f, glyphPaint)
                val arrow = Path().apply {
                    moveTo(cx - radius * 0.30f, cy + radius * 0.06f)
                    lineTo(cx, cy + radius * 0.36f)
                    lineTo(cx + radius * 0.30f, cy + radius * 0.06f)
                }
                canvas.drawPath(arrow, glyphPaint)
            }

            BadgeGlyph.ELLIPSIS -> {
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = WidgetColors.OUTER_SURFACE
                }
                val r = sizePx * 0.045f
                canvas.drawCircle(cx - radius * 0.38f, cy, r, dotPaint)
                canvas.drawCircle(cx, cy, r, dotPaint)
                canvas.drawCircle(cx + radius * 0.38f, cy, r, dotPaint)
            }

            BadgeGlyph.DASH -> {
                canvas.drawLine(cx - radius * 0.35f, cy, cx + radius * 0.35f, cy, glyphPaint)
            }
        }
    }
}
