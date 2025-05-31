package com.example.navi26

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.min
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.max // min/max関数を使用するためにインポート

class AltGraphView : View {

    private var alt = 0f // 現在のalt値 (ゲージの満たされ具合として使用)
    private lateinit var backgroundPaint: Paint // ゲージの背景円を描画するPaint
    private lateinit var fillArcPaint: Paint    // alt値に応じて満たされる円弧を描画するPaint
    private lateinit var outlineArcPaint: Paint // ゲージの外枠（固定の円弧）を描画するPaint
    private lateinit var textPaint: Paint       // 数値を描画するPaint

    // ゲージの表示値範囲 (例: 高度0から10まで)
    private val minValue = 0.0f
    private val maxValue = 10.0f

    // ゲージの角度範囲 (例: 270度の掃引)
    // ゲージの開始角度 (時計の4時半方向)
    private val gaugeStartAngle = 135.0f
    // ゲージの最大掃引角度 (合計270度)
    private val gaugeMaxSweepAngle = 270.0f

    // コンストラクタ
    constructor(context: Context) : super(context) {
        init()
    }

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {
        init()
    }

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr) {
        init()
    }

    // Paintオブジェクトの初期化
    private fun init() {
        // ゲージ背景のPaint設定
        backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E0E0E0") // 薄い灰色
            style = Paint.Style.FILL // 塗りつぶし
        }

        // 満たされる円弧のPaint設定
        fillArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#42A5F5") // 青色
            style = Paint.Style.STROKE // 線
            strokeWidth = dpToPx(16f) // 線の太さ (16dp)
            strokeCap = Paint.Cap.ROUND // 線の端を丸くする
        }

        // ゲージの外枠（固定の円弧）のPaint設定
        outlineArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9E9E9E") // 暗い灰色
            style = Paint.Style.STROKE // 線
            strokeWidth = dpToPx(18f) // 線の太さ (fillArcPaintより少し太くして外枠感を出す)
            strokeCap = Paint.Cap.ROUND // 線の端を丸くする
        }

        // テキストのPaint設定
        textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK // 黒色
            textSize = dpToPx(24f) // テキストサイズ (24dp)
            textAlign = Paint.Align.CENTER // 中央揃え
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val width = width.toFloat()  // ビューの幅
        val height = height.toFloat() // ビューの高さ
        val centerX = width / 2f // 中心X座標
        val centerY = height / 2f // 中心Y座標
        // 半径 (パディングを考慮し、ビューの短い辺の半分から20dp引く)
        val radius = min(width, height) / 2f - dpToPx(20f)

        // ゲージの背景円を描画
        canvas.drawCircle(centerX, centerY, radius, backgroundPaint)

        // 目盛り円弧を描画するためのRectF (円弧の範囲)
        val arcRect = RectF(centerX - radius, centerY - radius, centerX + radius, centerY + radius)

        // ゲージの外枠（固定の円弧）を描画
        canvas.drawArc(arcRect, gaugeStartAngle, gaugeMaxSweepAngle, false, outlineArcPaint)

        // --- alt値に応じて満たされるゲージの描画 ---
        // alt値の範囲 (maxValue - minValue) をゲージの角度範囲 (gaugeMaxSweepAngle) にマッピング
        val range = maxValue - minValue
        val normalizedValue = (alt - minValue) / range // 0.0f ~ 1.0f に正規化
        val currentFillSweepAngle = normalizedValue * gaugeMaxSweepAngle // 現在のalt値に応じた掃引角度

        // 満たされる円弧を描画 (開始角度から現在の掃引角度まで)
        canvas.drawArc(arcRect, gaugeStartAngle, currentFillSweepAngle, false, fillArcPaint)

        // --- 現在のalt値をテキストで表示 ---
        val valueText = String.format("%.2f", alt) // 小数点以下2桁まで表示
        // テキストの垂直方向の中心を計算
        val textY = centerY - ((textPaint.descent() + textPaint.ascent()) / 2f)
        canvas.drawText(valueText, centerX, textY, textPaint) // 中心に表示
    }

    /**
     * alt値を更新し、ビューを再描画します。
     * 値は定義された最小値と最大値の範囲内にクランプされます。
     * @param altValue 新しいalt値
     */
    fun updateALT(altValue: Float) {
        // 値を範囲内にクランプ (min <= altValue <= max)
        alt = max(minValue, min(maxValue, altValue))
        invalidate() // onDraw()を呼び出してビューを再描画
    }

    // dp (Density-independent Pixels) を px (Pixels) に変換するヘルパーメソッド
    private fun dpToPx(dp: Float): Float {
        return dp * resources.displayMetrics.density
    }
}