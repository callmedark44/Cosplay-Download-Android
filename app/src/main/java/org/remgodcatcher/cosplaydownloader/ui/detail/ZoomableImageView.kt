package org.remgodcatcher.cosplaydownloader.ui.detail

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Matrix
import android.graphics.PointF
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.appcompat.widget.AppCompatImageView
import kotlin.math.min

class ZoomableImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatImageView(context, attrs, defStyleAttr) {

    private var mode = NONE
    private var saveScale = 1f
    private var maxScale = 5f
    private var minScale = 1f
    private var fitScale = 1f
    private var origWidth = 0f
    private var origHeight = 0f
    private var viewWidth = 0
    private var viewHeight = 0

    private val start = PointF()
    private var zoomStartScale = 1f
    private var zoomStartTx = 0f
    private var zoomStartTy = 0f
    private var zoomStartSpan = 0f
    private val scaleDetector: ScaleGestureDetector
    private val gestureDetector: GestureDetector

    companion object {
        private const val NONE = 0
        private const val DRAG = 1
        private const val ZOOM = 2
    }

    init {
        scaleDetector = ScaleGestureDetector(context, ScaleListener())
        gestureDetector = GestureDetector(context, GestureListener())
        scaleType = ScaleType.MATRIX
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        viewWidth = w
        viewHeight = h
        fitImage()
    }

    override fun setImageDrawable(drawable: android.graphics.drawable.Drawable?) {
        super.setImageDrawable(drawable)
        post { fitImage() }
    }

    private fun fitImage() {
        if (drawable == null || drawable!!.intrinsicWidth <= 0 || drawable!!.intrinsicHeight <= 0) return
        if (viewWidth <= 0 || viewHeight <= 0) return
        val dw = drawable!!.intrinsicWidth.toFloat()
        val dh = drawable!!.intrinsicHeight.toFloat()
        origWidth = dw
        origHeight = dh

        val sx = viewWidth / dw
        val sy = viewHeight / dh
        val scale = min(sx, sy)
        fitScale = scale
        minScale = scale
        maxScale = scale * 8f
        saveScale = scale

        val tx = (viewWidth - dw * scale) / 2f
        val ty = (viewHeight - dh * scale) / 2f
        imageMatrix = buildMatrix(scale, tx, ty)
    }

    private fun buildMatrix(scale: Float, tx: Float, ty: Float): Matrix {
        val m = FloatArray(9)
        m[Matrix.MSCALE_X] = scale
        m[Matrix.MSKEW_X] = 0f
        m[Matrix.MTRANS_X] = tx
        m[Matrix.MSKEW_Y] = 0f
        m[Matrix.MSCALE_Y] = scale
        m[Matrix.MTRANS_Y] = ty
        m[Matrix.MPERSP_0] = 0f
        m[Matrix.MPERSP_1] = 0f
        m[Matrix.MPERSP_2] = 1f
        val mat = Matrix()
        mat.setValues(m)
        return mat
    }

    private fun getScale(): Float {
        val m = FloatArray(9)
        imageMatrix.getValues(m)
        return m[Matrix.MSCALE_X]
    }

    private fun getTransX(): Float {
        val m = FloatArray(9)
        imageMatrix.getValues(m)
        return m[Matrix.MTRANS_X]
    }

    private fun getTransY(): Float {
        val m = FloatArray(9)
        imageMatrix.getValues(m)
        return m[Matrix.MTRANS_Y]
    }

    private fun setMatrixValues(scale: Float, tx: Float, ty: Float) {
        val mat = buildMatrix(scale, tx, ty)
        imageMatrix = mat
        saveScale = scale
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                start.set(event.x, event.y)
                mode = DRAG
                if (saveScale > fitScale * 1.01f) {
                    parent.requestDisallowInterceptTouchEvent(true)
                }
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                mode = ZOOM
                parent.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount == 1 && saveScale > minScale) {
                    parent.requestDisallowInterceptTouchEvent(true)
                    val dx = event.x - start.x
                    val dy = event.y - start.y
                    start.set(event.x, event.y)
                    val curTx = getTransX() + dx
                    val curTy = getTransY() + dy
                    setMatrixValues(saveScale, curTx, curTy)
                    fixTrans()
                }
            }
            MotionEvent.ACTION_UP -> {
                mode = NONE
            }
            MotionEvent.ACTION_POINTER_UP -> {
                mode = NONE
                if (event.pointerCount == 2) {
                    val remainingIdx = if (event.actionIndex == 0) 1 else 0
                    start.set(event.getX(remainingIdx), event.getY(remainingIdx))
                    if (saveScale > fitScale * 1.01f) {
                        parent.requestDisallowInterceptTouchEvent(true)
                    }
                }
            }
        }
        invalidate()
        return true
    }

    private fun fixTrans() {
        var tx = getTransX()
        var ty = getTransY()
        val curW = origWidth * saveScale
        val curH = origHeight * saveScale

        if (curW < viewWidth) {
            tx = (viewWidth - curW) / 2f
        } else {
            tx = tx.coerceIn(viewWidth - curW, 0f)
        }

        if (curH < viewHeight) {
            ty = (viewHeight - curH) / 2f
        } else {
            ty = ty.coerceIn(viewHeight - curH, 0f)
        }

        setMatrixValues(saveScale, tx, ty)
    }

    private inner class ScaleListener : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
            zoomStartScale = getScale()
            zoomStartTx = getTransX()
            zoomStartTy = getTransY()
            zoomStartSpan = detector.currentSpan
            return true
        }

        override fun onScale(detector: ScaleGestureDetector): Boolean {
            val focusX = detector.focusX
            val focusY = detector.focusY

            val spanRatio = detector.currentSpan / zoomStartSpan
            val sensitivity = 2.5f
            val adjustedRatio = 1f + (spanRatio - 1f) * sensitivity
            val newScale = (zoomStartScale * adjustedRatio).coerceIn(minScale, maxScale)
            val ratio = newScale / zoomStartScale
            val newTx = focusX - (focusX - zoomStartTx) * ratio
            val newTy = focusY - (focusY - zoomStartTy) * ratio

            setMatrixValues(newScale, newTx, newTy)
            invalidate()
            return true
        }

        override fun onScaleEnd(detector: ScaleGestureDetector) {
            fixTrans()
        }
    }

    private inner class GestureListener : GestureDetector.SimpleOnGestureListener() {
        override fun onDoubleTap(e: MotionEvent): Boolean {
            if (saveScale <= fitScale * 1.1f) {
                animateTo(fitScale * 2.5f, e.x, e.y)
            } else {
                animateTo(fitScale, e.x, e.y)
            }
            return true
        }

        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            performClick()
            return true
        }
    }

    private fun animateTo(targetScale: Float, focusX: Float, focusY: Float) {
        val startScale = saveScale
        val startTx = getTransX()
        val startTy = getTransY()

        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 250
            addUpdateListener { anim ->
                val t = anim.animatedFraction
                val curScale = startScale + (targetScale - startScale) * t
                val ratio = curScale / startScale
                val curTx = focusX - (focusX - startTx) * ratio
                val curTy = focusY - (focusY - startTy) * ratio
                setMatrixValues(curScale, curTx, curTy)
                fixTrans()
                invalidate()
            }
        }
        animator.start()
    }

    fun reset() {
        post { fitImage() }
    }
}
