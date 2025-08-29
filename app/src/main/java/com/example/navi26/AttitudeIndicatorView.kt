package com.example.navi26

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

class AttitudeIndicatorView : View {

    private var pitch = -0f // ピッチ角
    private var roll = 0f // ロール角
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
        val centerY = height / 2f

//        paint.style = Paint.Style.FILL

        canvas.drawColor(Color.BLACK) // 背景を黒に設定
        canvas.translate(centerX, centerY) // 原点を中心に移動

        canvas.save()
        //水平線
        val rollText = roll.toString()
        canvas.rotate(-roll)
        paint.color= Color.WHITE
        canvas.drawLine(-width / 2f, -5 * pitch, width / 2f, -5 * pitch, paint)
        val path = Path()
        path.moveTo(-width / 2f, -5 * pitch)
        path.lineTo(width / 2f, -5 * pitch)
        path.lineTo(width / 2f, canvas.height.toFloat()) // 塗りつぶし領域の終点
        path.lineTo(-width / 2f, canvas.height.toFloat()) // 塗りつぶし領域の始点
        path.close()

        // 塗りつぶしスタイルを設定
        paint.style = Paint.Style.FILL //塗りつぶしスタイルに設定
        paint.color = Color.argb(100, 0, 0, 255)

        // パスを塗りつぶし
        canvas.drawPath(path, paint)

        paint.color = Color.CYAN // 文字色を青に設定
        paint.textSize = 48f
        paint.style = Paint.Style.FILL // 文字色を塗りつぶしスタイルに設定
        canvas.drawText(rollText, 200f, -5 * pitch - 10f, paint)

        canvas.restore()

        // ピッチスケール
        paint.color = Color.GREEN
        val pitch2 = -pitch
        val pitchText = (pitch2).toString()
        for (i in -150..150 step 15) {
            canvas.save()
            canvas.rotate(-roll)
            paint.textSize = 48f // 文字サイズを48ピクセルに設定
            canvas.drawText(pitchText, -40f, -150f, paint) // テキストを少し下にずらす
            if (i == 0) {
                paint.color = Color.RED // 0度の線の色を赤にする（例）
            } else {
                paint.color = Color.GREEN // デフォルトの色に戻す
            }
            canvas.drawLine(-140f, i.toFloat(), -80f, i.toFloat(), paint)
            canvas.drawLine(140f, i.toFloat(), 80f, i.toFloat(), paint)

            // 目盛りテキストの描画
//            paint.textSize = 15f
//            val j = i / 5
//            val text = j.toString()
//            canvas.drawText(text, -160f, i.toFloat() + 5f, paint) // テキストを少し下にずらす
//            canvas.drawText(text, 150f, i.toFloat() + 5f, paint) // テキストを少し下にずらす

            canvas.restore()
        }


        //機体記号
        paint.style = Paint.Style.STROKE
        paint.color=Color.GREEN
        canvas.drawLine(-240f, 0f, -40f, 0f, paint)
        canvas.drawLine(240f, 0f, 40f, 0f, paint)
        val rect = RectF(-40f, -40f, 40f, 40f) // 半円を描画する領域
        canvas.drawArc(rect, 180f, -180f, false, paint)
        canvas.save()
        paint.color= Color.RED
        canvas.drawLine(-20f, 0f, 20f, 0f, paint)
        canvas.drawLine(0f, -20f, 0f, 20f, paint)
        canvas.restore()


        // バンクスケール
//        val oval = RectF(-100f, -250f, 100f, -50f)
//        canvas.drawArc(oval, roll - 45f, 90f, false, paint)
    }

    fun updateADI(pitchValue: Float, rollValue: Float) {
        pitch = pitchValue
        roll = rollValue
        invalidate() // 再描画
    }
}