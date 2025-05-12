package com.example.navi26

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
// kotlin.math.roundToInt はFloat型を維持するため不要になります

// 1. 全ての姿勢角を受け取るためのインターフェースを定義
interface OrientationSensorListener {
    fun onOrientationChanged(azimuth2: Float, pitch2: Float, roll2: Float) // <-- Float型の引数
    fun onSensorNotAvailable() // センサーが見つからない場合を通知
}

// 2. センサーデータの取得と姿勢角計算を担当するクラス

class GetSmartphoneAttitude (
    private val sensorManager: SensorManager,
    private val listener: OrientationSensorListener // 3. コールバックを受け取るリスナー
) : SensorEventListener {

    private var accelerometer: Sensor? = null
    private var magnetometer: Sensor? = null

    // 加速度センサーと地磁気センサーの値を格納する配列
    private val gravity = FloatArray(3)
    private val geomagnetic = FloatArray(3)

    // 回転行列と姿勢角を格納する配列
    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3) // 方位角、ピッチ、ロール (ラジアン)

    init {
        // コンストラクタでセンサーインスタンスを取得
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        magnetometer = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        // センサーが見つからない場合はリスナーに通知
        if (accelerometer == null || magnetometer == null) {
            listener.onSensorNotAvailable()
        }
    }

    // 4. センサーリスナーの登録を開始するメソッド（MainActivityのonResumeから呼び出す）
    fun startListening() {
        accelerometer?.also {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        magnetometer?.also {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    // 5. センサーリスナーの解除を行うメソッド（MainActivityのonPauseから呼び出す）
    fun stopListening() {
        sensorManager.unregisterListener(this)
    }

    // SensorEventListenerインターフェースの実装
    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return

        // センサーの種類に応じてデータをコピー
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> System.arraycopy(event.values, 0, gravity, 0, 3)
            Sensor.TYPE_MAGNETIC_FIELD -> System.arraycopy(event.values, 0, geomagnetic, 0, 3)
        }

        // 回転行列の計算
        val success = SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)

        if (success) {
            // 姿勢角（方位角、ピッチ、ロール）の計算
            // orientationAngles[0]: 方位角 (Azimuth) - Z軸周りの回転
            // orientationAngles[1]: ピッチ (Pitch) - X軸周りの回転
            // orientationAngles[2]: ロール (Roll) - Y軸周りの回転
            SensorManager.getOrientation(rotationMatrix, orientationAngles)

            // 方位角 (Azimuth): ラジアンを度数に変換し、0-360度の範囲に調整 (Float型を維持)
            var azimuthInDegrees = Math.toDegrees(orientationAngles[0].toDouble()).toFloat() // Double -> Float
            if (azimuthInDegrees < 0) {
                azimuthInDegrees += 360.0f // Float型で加算
            }

            // ピッチ (Pitch): ラジアンを度数に変換 (Float型を維持)
            val pitchInDegrees = Math.toDegrees(orientationAngles[1].toDouble()).toFloat() // Double -> Float

            // ロール (Roll): ラジアンを度数に変換 (Float型を維持)
            val rollInDegrees = Math.toDegrees(orientationAngles[2].toDouble()).toFloat() // Double -> Float

            // 呼び出し元（MainActivity）に全ての角度の変更を通知
            listener.onOrientationChanged(azimuthInDegrees, pitchInDegrees, rollInDegrees)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // センサーの精度が変更されたときの処理（必要に応じて実装）
    }
}