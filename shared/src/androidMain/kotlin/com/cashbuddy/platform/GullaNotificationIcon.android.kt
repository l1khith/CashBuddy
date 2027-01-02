// NO-NETWORK
package com.cashbuddy.platform

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.IconCompat
import com.cashbuddy.presentation.components.OrbMood
import com.cashbuddy.presentation.theme.BackgroundDark
import com.cashbuddy.presentation.theme.SurfaceDark
import com.cashbuddy.presentation.theme.TextPrimaryDark
import java.util.EnumMap

/**
 * Zero-asset Android Canvas renderer for the Gulla mascot in system notifications.
 * Produces pure monochrome white-on-transparent status-bar icons (smallIcon) and
 * obsidian tile avatars (largeIcon) cached once per [OrbMood].
 */
object GullaNotificationIcon {
    private const val SMALL_SIZE_PX = 48
    private const val LARGE_SIZE_PX = 128

    private val smallCache = EnumMap<OrbMood, IconCompat>(OrbMood::class.java)
    private val largeCache = EnumMap<OrbMood, Bitmap>(OrbMood::class.java)

    fun smallIcon(mood: OrbMood): IconCompat =
        smallCache.getOrPut(mood) {
            IconCompat.createWithBitmap(renderSmallBitmap(mood))
        }

    fun largeIcon(mood: OrbMood): Bitmap =
        largeCache.getOrPut(mood) {
            renderLargeBitmap(mood)
        }

    private fun renderSmallBitmap(mood: OrbMood): Bitmap {
        val bitmap = createBitmap(SMALL_SIZE_PX, SMALL_SIZE_PX)
        val canvas = Canvas(bitmap)
        val layerId = canvas.saveLayer(0f, 0f, SMALL_SIZE_PX.toFloat(), SMALL_SIZE_PX.toFloat(), null)

        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val cutoutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.TRANSPARENT
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            style = Paint.Style.FILL
        }
        val cutoutStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.TRANSPARENT
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        drawGulla(
            canvas = canvas,
            cx = SMALL_SIZE_PX / 2f,
            cy = SMALL_SIZE_PX / 2f,
            d = SMALL_SIZE_PX * 0.90f,
            mood = mood,
            bodyPaint = bodyPaint,
            featureFillPaint = cutoutPaint,
            featureStrokePaint = cutoutStrokePaint
        )

        canvas.restoreToCount(layerId)
        return bitmap
    }

    private fun renderLargeBitmap(mood: OrbMood): Bitmap {
        val bitmap = createBitmap(LARGE_SIZE_PX, LARGE_SIZE_PX)
        val canvas = Canvas(bitmap)

        val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SurfaceDark.toArgb()
            style = Paint.Style.FILL
        }
        val cornerRadius = LARGE_SIZE_PX * 0.24f
        canvas.drawRoundRect(
            RectF(0f, 0f, LARGE_SIZE_PX.toFloat(), LARGE_SIZE_PX.toFloat()),
            cornerRadius,
            cornerRadius,
            tilePaint
        )

        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TextPrimaryDark.toArgb()
            style = Paint.Style.FILL
        }
        val featureFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BackgroundDark.toArgb()
            style = Paint.Style.FILL
        }
        val featureStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BackgroundDark.toArgb()
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        drawGulla(
            canvas = canvas,
            cx = LARGE_SIZE_PX / 2f,
            cy = LARGE_SIZE_PX / 2f,
            d = LARGE_SIZE_PX * 0.68f,
            mood = mood,
            bodyPaint = bodyPaint,
            featureFillPaint = featureFillPaint,
            featureStrokePaint = featureStrokePaint
        )
        return bitmap
    }

    private fun drawGulla(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        d: Float,
        mood: OrbMood,
        bodyPaint: Paint,
        featureFillPaint: Paint,
        featureStrokePaint: Paint
    ) {
        val bodyW = d * 0.84f
        val bodyH = d * 0.80f
        val footH = d * 0.12f
        val footW = d * 0.17f

        val left = cx - bodyW / 2f
        val right = cx + bodyW / 2f
        val top = cy - (bodyH + footH) / 2f
        val bodyBottom = top + bodyH

        // 1. Two vault feet tucked under the body
        val footR = footW * 0.45f
        canvas.drawRoundRect(
            RectF(left + bodyW * 0.14f, bodyBottom - footH * 0.45f, left + bodyW * 0.14f + footW, bodyBottom + footH),
            footR,
            footR,
            bodyPaint
        )
        canvas.drawRoundRect(
            RectF(right - bodyW * 0.14f - footW, bodyBottom - footH * 0.45f, right - bodyW * 0.14f, bodyBottom + footH),
            footR,
            footR,
            bodyPaint
        )

        // 2. Arched Gullak vault body
        val bodyPath = Path().apply {
            val bottomR = bodyW * 0.22f
            val archStartY = top + bodyH * 0.48f
            moveTo(left, archStartY)
            cubicTo(left, top, right, top, right, archStartY)
            lineTo(right, bodyBottom - bottomR)
            quadTo(right, bodyBottom, right - bottomR, bodyBottom)
            lineTo(left + bottomR, bodyBottom)
            quadTo(left, bodyBottom, left, bodyBottom - bottomR)
            close()
        }
        canvas.drawPath(bodyPath, bodyPaint)

        // 3. Coin slot indent
        val slotW = bodyW * 0.34f
        val slotH = (d * 0.068f).coerceAtLeast(2.2f)
        canvas.drawRoundRect(
            RectF(cx - slotW / 2f, top + bodyH * 0.14f, cx + slotW / 2f, top + bodyH * 0.14f + slotH),
            slotH / 2f,
            slotH / 2f,
            featureFillPaint
        )

        // 4. Mood-aware eyes
        val eyeW = bodyW * 0.145f
        val baseEyeH = bodyH * 0.26f
        val eyeGap = bodyW * 0.16f
        val baseEyeCenterY = top + bodyH * 0.54f
        val eyeR = eyeW / 2f

        val (leftEyeH, leftOffsetY, rightEyeH, rightOffsetY) = when (mood) {
            OrbMood.NEUTRAL -> arrayOf(baseEyeH, 0f, baseEyeH, 0f)
            OrbMood.HAPPY -> arrayOf(baseEyeH * 0.80f, -bodyH * 0.03f, baseEyeH * 0.80f, -bodyH * 0.03f)
            OrbMood.SAD -> arrayOf(baseEyeH * 0.78f, bodyH * 0.03f, baseEyeH * 0.78f, bodyH * 0.03f)
            OrbMood.DOUBTFUL -> arrayOf(baseEyeH, 0f, baseEyeH * 0.65f, -bodyH * 0.045f)
        }

        val leftX = cx - eyeGap / 2f - eyeW
        val rightX = cx + eyeGap / 2f

        canvas.drawRoundRect(
            RectF(leftX, baseEyeCenterY + leftOffsetY - leftEyeH / 2f, leftX + eyeW, baseEyeCenterY + leftOffsetY + leftEyeH / 2f),
            eyeR,
            eyeR,
            featureFillPaint
        )
        canvas.drawRoundRect(
            RectF(rightX, baseEyeCenterY + rightOffsetY - rightEyeH / 2f, rightX + eyeW, baseEyeCenterY + rightOffsetY + rightEyeH / 2f),
            eyeR,
            eyeR,
            featureFillPaint
        )

        // 5. Mood-aware mouth
        val mouthStroke = (d * 0.052f).coerceAtLeast(2.0f)
        featureStrokePaint.strokeWidth = mouthStroke
        val mouthW = bodyW * 0.28f
        val mouthY = top + bodyH * 0.77f
        val mouthPath = Path()

        when (mood) {
            OrbMood.NEUTRAL -> {
                canvas.drawLine(cx - mouthW * 0.4f, mouthY, cx + mouthW * 0.4f, mouthY, featureStrokePaint)
            }

            OrbMood.HAPPY -> {
                mouthPath.moveTo(cx - mouthW / 2f, mouthY - bodyH * 0.02f)
                mouthPath.quadTo(cx, mouthY + bodyH * 0.11f, cx + mouthW / 2f, mouthY - bodyH * 0.02f)
                canvas.drawPath(mouthPath, featureStrokePaint)
            }

            OrbMood.SAD -> {
                mouthPath.moveTo(cx - mouthW / 2f, mouthY + bodyH * 0.06f)
                mouthPath.quadTo(cx, mouthY - bodyH * 0.06f, cx + mouthW / 2f, mouthY + bodyH * 0.06f)
                canvas.drawPath(mouthPath, featureStrokePaint)
            }

            OrbMood.DOUBTFUL -> {
                canvas.drawLine(
                    cx - mouthW * 0.45f,
                    mouthY + bodyH * 0.025f,
                    cx + mouthW * 0.45f,
                    mouthY - bodyH * 0.035f,
                    featureStrokePaint
                )
            }
        }
    }
}
