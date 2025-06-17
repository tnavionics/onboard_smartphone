package com.example.navi26

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.min
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.max // min/max関数を使用するためにインポート

class AltGraphView : View {

    private var alt = 0f // 現在のalt値 (ゲージの満たされ具合として使用)
    private lateinit var backgroundPaint: Paint // ゲージの背景扇形を描画するPaint
    private lateinit var fillArcPaint: Paint    // alt値に応じて満たされる円弧を描画するPaint
    private lateinit var valueTextPaint: Paint  // 数値を描画するPaint
    private lateinit var labelTextPaint: Paint  // ラベル「ALT」を描画するPaint
    private lateinit var tickLinePaint: Paint   // 目盛りの線を描画するPaint
    private lateinit var tickTextPaint: Paint   // 目盛りの数値ラベルを描画するPaint

    // ゲージの表示値範囲 (例: 高度0から10まで)
    private val minValue = 0.0f
    private val maxValue = 10.0f

    // ゲージの角度範囲 (例: 270度の掃引)
    // ゲージの開始角度 (時計の4時半方向)
    private val gaugeStartAngle = 135.0f
    // ゲージの最大掃引角度 (合計270度)
    private val gaugeMaxSweepAngle = 270.0f

    // 目盛りの設定
    private val numMajorTicks = 5 // 主要な目盛りの数 (例: 0, 2.5, 5.0, 7.5, 10.0)
    private val numMinorTicksPerMajor = 5 // 主要な目盛りの間の補助的な目盛りの数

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
            color = Color.BLACK // 背景を黒に変更
            style = Paint.Style.FILL // 塗りつぶし
        }

        // 満たされる円弧のPaint設定
        fillArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00B0FF") // 鮮やかな青色に変更
            style = Paint.Style.STROKE // 線
            strokeWidth = dpToPx(24f) // 線の太さを太く (24dp)
            strokeCap = Paint.Cap.BUTT // 線の端を平らに変更
        }

        // 数値テキストのPaint設定
        valueTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE // 黒い背景に合わせて白色に変更
            textSize = dpToPx(48f) // テキストサイズを大きく (48dp)
            textAlign = Paint.Align.CENTER // 中央揃え
            isFakeBoldText = true // 太字にする
        }

        // ラベル「ALT」のPaint設定
        labelTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE // 白色に変更
            textSize = dpToPx(20f) // テキストサイズ (20dp)
            textAlign = Paint.Align.CENTER // 中央揃え
        }

        // 目盛りの線を描画するPaint設定
        tickLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9E9E9E") // 目盛りの線の色 (暗い灰色)
            style = Paint.Style.STROKE // 線
            strokeWidth = dpToPx(2f) // 線の太さ
            strokeCap = Paint.Cap.BUTT // 線の端を四角にする
        }

        // 目盛りの数値ラベルを描画するPaint設定
        tickTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE // 目盛りの数値の色
            textSize = dpToPx(16f) // 目盛りの数値のサイズ
            textAlign = Paint.Align.CENTER // 中央揃え
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val width = width.toFloat()  // ビューの幅
        val height = height.toFloat() // ビューの高さ
        val centerX = width / 2f // 中心X座標
        val centerY = height / 2f // 中心Y座標

        // ゲージの描画領域の半径 (最も外側の縁まで)
        val outerRadius = min(width, height) / 2f - dpToPx(10f) // パディングを考慮

        // 背景の扇形を描画するためのRectF
        val backgroundArcRect = RectF(centerX - outerRadius, centerY - outerRadius, centerX + outerRadius, centerY + outerRadius)

        // ゲージの背景扇形を描画 (useCenter = true で扇形になる)
        canvas.drawArc(backgroundArcRect, gaugeStartAngle, gaugeMaxSweepAngle, true, backgroundPaint)

        // 満たされる円弧と目盛りを描画するためのRectF
        // 塗りつぶし円弧のストロークがこのRectFの中心に描画されるように調整
        val fillArcStrokeHalf = fillArcPaint.strokeWidth / 2f
        val gaugeArcRadius = outerRadius - fillArcStrokeHalf // 塗りつぶし円弧の中心半径

        val arcRect = RectF(centerX - gaugeArcRadius,
            centerY - gaugeArcRadius,
            centerX + gaugeArcRadius,
            centerY + gaugeArcRadius)

        // --- alt値に応じて満たされるゲージの描画 ---
        // alt値の範囲 (maxValue - minValue) をゲージの角度範囲 (gaugeMaxSweepAngle) にマッピング
        val range = maxValue - minValue
        val normalizedValue = (alt - minValue) / range // 0.0f ~ 1.0f に正規化
        val currentFillSweepAngle = normalizedValue * gaugeMaxSweepAngle // 現在のalt値に応じた掃引角度

        // 満たされる円弧を描画 (開始角度から現在の掃引角度まで)
        canvas.drawArc(arcRect, gaugeStartAngle, currentFillSweepAngle, false, fillArcPaint)

        // --- 目盛りとラベルの描画 ---
        val majorTickLength = dpToPx(15f) // 主要な目盛りの長さ
        val minorTickLength = dpToPx(8f)  // 補助的な目盛りの長さ

        // 目盛りの描画開始半径と終了半径
        val tickOuterRadius = gaugeArcRadius + fillArcStrokeHalf + dpToPx(5f) // 塗りつぶし円弧の外側から少し離す
        val tickInnerRadiusMajor = tickOuterRadius - majorTickLength
        val tickInnerRadiusMinor = tickOuterRadius - minorTickLength

        // 全体の目盛り位置の数 (主要な目盛りと補助的な目盛りを含む)
        val totalMajorDivisions = numMajorTicks - 1 // 例: 0-2.5, 2.5-5.0 のように4つの区間
        val totalTickPositions = totalMajorDivisions * numMinorTicksPerMajor + 1 // 例: 4 * 5 + 1 = 21個の目盛り位置

        // 各目盛り位置間の角度
        val anglePerTickPosition = gaugeMaxSweepAngle / (totalTickPositions - 1)

        for (i in 0 until totalTickPositions) {
            val currentAngle = gaugeStartAngle + i * anglePerTickPosition
            val isMajorTick = (i % numMinorTicksPerMajor == 0)

            val currentTickInnerRadius = if (isMajorTick) tickInnerRadiusMajor else tickInnerRadiusMinor

            // 角度をラジアンに変換
            val angleRad = Math.toRadians(currentAngle.toDouble()).toFloat()

            // 目盛りの線の開始点と終了点を計算
            val startX = centerX + currentTickInnerRadius * cos(angleRad)
            val startY = centerY + currentTickInnerRadius * sin(angleRad)
            val endX = centerX + tickOuterRadius * cos(angleRad)
            val endY = centerY + tickOuterRadius * sin(angleRad)

            canvas.drawLine(startX, startY, endX, endY, tickLinePaint)

            // 主要な目盛りの数値ラベルを描画
            if (isMajorTick) {
                val tickValue = minValue + (maxValue - minValue) * (i.toFloat() / (totalTickPositions - 1).toFloat())
                val tickText = String.format("%.1f", tickValue) // 小数点以下1桁で表示

                // テキストを目盛りの外側に配置
                val textOffsetRadius = tickOuterRadius + dpToPx(10f) // 目盛り線からテキストまでの距離
                val textX = centerX + textOffsetRadius * cos(angleRad)
                val textY = centerY + textOffsetRadius * sin(angleRad)

                // テキストの描画位置を微調整して、円弧に沿って中央に配置されるようにする
                // Paint.Align.CENTER が水平方向の中央揃えを行う。
                // 垂直方向は、テキストの高さの半分を考慮して調整。
                val textBounds = Rect()
                tickTextPaint.getTextBounds(tickText, 0, tickText.length, textBounds)
                val adjustedTextY = textY + textBounds.height() / 2f // 垂直方向の中心に合わせる

                canvas.drawText(tickText, textX, adjustedTextY, tickTextPaint)
            }
        }

        // --- 現在のalt値をテキストで表示 ---
        val valueText = String.format("%.2f", alt) // 小数点以下2桁まで表示
        // テキストの垂直方向の中心を計算
        val valueTextY = centerY - ((valueTextPaint.descent() + valueTextPaint.ascent()) / 2f) - dpToPx(10f) // 少し上に移動
        canvas.drawText(valueText, centerX, valueTextY, valueTextPaint) // 中心に表示

        // --- ラベル「ALT」をテキストで表示 ---
        val labelText = "ALT"
        val labelTextY = centerY + dpToPx(20f) // 数値の下に配置
        canvas.drawText(labelText, centerX, labelTextY, labelTextPaint)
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
