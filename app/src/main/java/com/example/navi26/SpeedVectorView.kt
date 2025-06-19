package com.example.navi26

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable // BitmapDrawable をインポート
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat // ContextCompat をインポート
import kotlin.math.min
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.max

// res/drawableフォルダに 'custom_marker.png' (または他の画像形式) を追加してください。
// 例として、上向きの矢印やコンパスの針のような画像が適しています。

class SpeedVectorView : View { // クラス名を SpeedVectorView に変更

    private var bearing: Float = 0f // 現在の方位角 (0-360度, 北が0度, 時計回り)
    private lateinit var backgroundPaint: Paint // 背景円を描画するPaint
    private lateinit var markerBitmap: Bitmap   // 方位マーカーとして使用する画像 (Bitmap)
    private lateinit var markerPaint: Paint     // Bitmapを描画するためのPaint
    private lateinit var centerDotPaint: Paint  // 中心点を描画するPaint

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

    // PaintオブジェクトとBitmapの初期化
    private fun init() {
        // 背景円のPaint設定
        backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK // 背景を黒に変更
            style = Paint.Style.FILL // 塗りつぶし
        }

        // マーカーBitmapを描画するためのPaint設定
        markerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            // Bitmapを描画する際は、通常はStyle.FILLやStrokeWidthは関係ありません。
            // 必要に応じて色フィルタなどを設定できます。
        }

        // 中心点のPaint設定
        centerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFC107") // 黄色 (アクセントカラー)
            style = Paint.Style.FILL // 塗りつぶし
        }

        // マーカー画像をロードし、スケーリング
        val originalDrawable = ContextCompat.getDrawable(context, R.drawable.custom_marker) // Context を使用
        if (originalDrawable is BitmapDrawable) {
            val originalBitmap = originalDrawable.bitmap
            // マーカー画像の表示サイズを dp で定義し、px に変換
            val targetMarkerWidthPx = dpToPx(30f).toInt()
            val targetMarkerHeightPx = dpToPx(40f).toInt()

            // Bitmap をターゲットサイズにスケーリング
            markerBitmap = Bitmap.createScaledBitmap(originalBitmap, targetMarkerWidthPx, targetMarkerHeightPx, true)
        } else {
            // R.drawable.custom_marker が見つからない、またはBitmapDrawableでない場合のフォールバック
            // エラーログを出すか、代替の描画を行う
            // ここでは、代替として赤い四角を描画するBitmapを作成します。
            val fallbackSizePx = dpToPx(40f).toInt()
            markerBitmap = Bitmap.createBitmap(fallbackSizePx, fallbackSizePx, Bitmap.Config.ARGB_8888)
            val tempCanvas = Canvas(markerBitmap)
            val tempPaint = Paint().apply { color = Color.RED }
            tempCanvas.drawRect(0f, 0f, fallbackSizePx.toFloat(), fallbackSizePx.toFloat(), tempPaint)
            // 必要に応じてログ出力: Log.e("SpeedVectorView", "custom_marker is not a BitmapDrawable or not found.")
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val width = width.toFloat()  // ビューの幅
        val height = height.toFloat() // ビューの高さ
        val centerX = width / 2f // 中心X座標
        val centerY = height / 2f // 中心Y座標
        // 半径 (パディングを考慮し、ビューの短い辺の半分から10dp引く)
        val radius = min(width, height) / 2f - dpToPx(10f)

        // 1. 背景円を描画
        canvas.drawCircle(centerX, centerY, radius, backgroundPaint)

        // 2. Canvasの状態を保存
        // これにより、マーカーの回転が他の描画要素に影響を与えないようにします。
        canvas.save()

        // 3. 方位角に基づいてCanvasを回転
        // bearing: 北が0度、時計回りが正の角度。
        // Canvasのrotate関数も時計回りが正の角度なので、そのままbearingの値を適用します。
        canvas.rotate(bearing, centerX, centerY)

        // 4. マーカー画像を中央上部に描画
        // 画像は回転する前に北（上方向）を指すように描画します。
        // markerBitmap は init() で既にスケーリング済み
        val markerWidth = markerBitmap.width.toFloat()
        val markerHeight = markerBitmap.height.toFloat()

        // 画像の描画位置を計算
        // 画像の中心が、円の上端から少し内側になるように調整
        val imageLeft = centerX - markerWidth / 2f
        val imageTop = centerY - radius + dpToPx(10f) // 円の上端から少し内側へ

        // スケーリング済みの Bitmap を描画
        canvas.drawBitmap(markerBitmap, imageLeft, imageTop, markerPaint)

        // 5. Canvasの状態を復元
        // これ以降の描画は、回転の影響を受けません。
        canvas.restore()

        // 6. 中心点を描画 (オプション)
        canvas.drawCircle(centerX, centerY, dpToPx(3f), centerDotPaint)
    }

    /**
     * 方位角を更新し、ビューを再描画します。
     * @param newBearing 新しい方位角 (度数法, 0-360)
     */
    fun updateBearing(newBearing: Float) {
        // 方位角を0-360度の範囲に正規化
        bearing = newBearing % 360f
        if (bearing < 0) {
            bearing += 360f
        }
        invalidate() // onDraw()を呼び出してビューを再描画
    }

    // dp (Density-independent Pixels) を px (Pixels) に変換するヘルパーメソッド
    private fun dpToPx(dp: Float): Float {
        return dp * resources.displayMetrics.density
    }
}