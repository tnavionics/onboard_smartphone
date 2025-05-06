package com.example.navi26

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

class PowerGraphView : View {

    private var power = 0f
    private var cadence = 0f
    private val paint = Paint()

    constructor(context: Context) : super(context) {
        init()
    }

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {
        init()
    }

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr) {
        init()
    }

    private fun init() {
        paint.color = Color.GREEN // 描画色を白に設定
        paint.style = Paint.Style.STROKE // 線のスタイル
        paint.strokeWidth = 2f // 線の太さ
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val centerX = width / 2f
        val centerY = 0f

        canvas.drawColor(Color.BLACK) // 背景を黒に設定
        canvas.save()

        // power をキャンバスの高さに比例するように正規化 (300w が最大値)
        val normalizedPower = (power / 300f) * canvas.height.toFloat()

        val path = Path()
        path.moveTo(-width / 2f, canvas.height.toFloat() - normalizedPower) // Y座標を調整
        path.lineTo(width / 2f, canvas.height.toFloat() - normalizedPower) // Y座標を調整
        path.lineTo(width / 2f, canvas.height.toFloat())
        path.lineTo(-width / 2f, canvas.height.toFloat())
        path.close()

        // 塗りつぶしスタイルを設定
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(100, 0, 0, 255)

        // パスを塗りつぶし
        canvas.drawPath(path, paint)

        canvas.restore()
    }

    fun updatePowerGraph(powerValue: Float) {
        power = powerValue
        invalidate() // 再描画
    }
}