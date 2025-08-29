package com.example.navi26
//This app is developed for human powered airplane
//The target of this app is correcting and showing data for effective flight
//import AttitudeIndicatorView
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.dsi.ant.plugins.antplus.pcc.AntPlusBikePowerPcc
import com.dsi.ant.plugins.antplus.pcc.MultiDeviceSearch
import com.dsi.ant.plugins.antplus.pcc.MultiDeviceSearch.SearchCallbacks
import com.dsi.ant.plugins.antplus.pcc.defines.DeviceType
import com.dsi.ant.plugins.antplus.pcc.defines.EventFlag
import com.dsi.ant.plugins.antplus.pcc.defines.RequestAccessResult
import com.dsi.ant.plugins.antplus.pccbase.AntPluginPcc
import com.dsi.ant.plugins.antplus.pccbase.AntPluginPcc.IPluginAccessResultReceiver
import com.dsi.ant.plugins.antplus.pccbase.MultiDeviceSearch.MultiDeviceSearchResult
import com.dsi.ant.plugins.antplus.pccbase.PccReleaseHandle
import com.example.navi26.SensorDataUploader.SensorValueProvider
import com.example.navi26.UsbListener.UsbDataListener
import kotlinx.coroutines.MainScope
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.EnumSet
import java.util.concurrent.TimeUnit
import android.hardware.SensorManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.view.WindowManager
//import com.example.app2026.R

class MainActivity : AppCompatActivity(), UsbDataListener, LocationListener, SensorDataUploader.SensorValueProvider, AgoraVoiceManager.AgoraEventListener {
    //initialize osm and location manager
    private lateinit var mapView: MapView
    private lateinit var locationManager: LocationManager
    private var currentBearing: Float = 0f
    private var myLocationMarker: Marker? = null
    //initialize textViews
    private lateinit var azimuthText: TextView//方位角
    private lateinit var pitchText: TextView//ピッチ
    private lateinit var rollText: TextView//ロール
//    private lateinit var altText: TextView  // 高度表示用
    private lateinit var airspeedText: TextView  // 対気速度表示用
    private lateinit var rudText: TextView  // ラダー舵角表示用
    private lateinit var eleText: TextView  // エレベーター舵角表示用
    private lateinit var tempText: TextView //温度
    private lateinit var powerText: TextView //出力
//    private lateinit var cadenceText: TextView //回転数

    private lateinit var elapsedTimeTextView: TextView
    private lateinit var distanceTextview: TextView
    private var startTime: Long = 0
    private var isRunning = false
    private val handler = Handler(Looper.getMainLooper())
    private val timerRunnable = object : Runnable {
        override fun run() {
            val millis = System.currentTimeMillis() - startTime
            val minutes = TimeUnit.MILLISECONDS.toMinutes(millis)
            val seconds = TimeUnit.MILLISECONDS.toSeconds(millis) % TimeUnit.MINUTES.toSeconds(1)
            val time = String.format("%02d:%02d", minutes, seconds)
            elapsedTimeTextView.text = time
            if (isRunning) {
                handler.postDelayed(this, 1000) // 1秒ごとに更新
            }
        }
    }

    private lateinit var sensorDataUploader: SensorDataUploader
//    private lateinit var attitudeIndicatorView: AttitudeIndicatorView
//    private lateinit var powerGraphView: PowerGraphView
    private lateinit var altGraphView: AltGraphView
    private lateinit var speedvectorview: SpeedVectorView
    private var sensorValueProvider: SensorValueProvider? = null

//    private lateinit var orientationSensorManager: GetSmartphoneAttitude

    private lateinit var agoraVoiceManager: AgoraVoiceManager // AgoraVoiceManagerのインスタンス
    // private val REQUEST_CODE_AUDIO = 1001
    private val PERMISSION_REQ_ID = 22

    private val REQUIRED_PERMISSIONS = arrayOf(
        Manifest.permission.RECORD_AUDIO
        // 必要に応じて他のパーミッションを追加
        // Manifest.permission.CAMERA // ビデオ通話を行う場合
        // Manifest.permission.POST_NOTIFICATIONS // Android 13 (API 33) 以降で通知を使用する場合
    )

    private var previousLocation: Location? = null
    private var totalDistance: Float = 0.0f

    private lateinit var polyline: Polyline

    private var latitude: Double = 0.0
    private var longitude: Double = 0.0

    private var azimuth : Float = 0f
    private var pitch : Float = 0f
    private var roll : Float = 0f

    private var azimuth3 : Float = 0f
    private var pitch3 : Float = 0f
    private var roll3 : Float = 0f

    private var alt : Float = 0f  // 高度
    private var speed : Float = 0f  // 対気速度
    private var rudder : Float = 0f  // ラダー舵角
    private var elevator : Float = 0f  // エレベーター舵角
    private var rudmodified : Float = 0f
    private var elemodified : Float = 0f
    private var temperature : Float = 0f
    private var pressure : Float = 0f
    private var humidity : Float = 0f
    private var power : Float = 0f
    private var cadence : Float = 0f
    private var intPower: Int = 0
    private var intCadence: Int = 0

    private var speedvector : Float = 0.0f

    var rudzero : Float = 0.0f
    var elezero : Float = 0.0f
    var pitchzero : Float = 0.0f
    var rollzero : Float = 0.0f
    var altzero : Float = 0.0f

    private lateinit var resetRudderElevator: ResetRudderElevator

    private val uiScope = MainScope() // Activityのライフサイクルに紐づいたスコープ
    private val usbListener = UsbListener(uiScope) // uiScopeを渡してUsblistenerオブジェクトを作成

    private var powerPcc: AntPlusBikePowerPcc? = null
    private var textStatus: TextView? = null
    private var multiDeviceSearch: MultiDeviceSearch? = null
    private var releaseHandle: PccReleaseHandle<AntPlusBikePowerPcc>? = null
    private var scaledDrawable: Drawable? = null
    private val stateReceiver = AntPluginPcc.IDeviceStateChangeReceiver { newDeviceState ->
        this@MainActivity.runOnUiThread {
            if (newDeviceState != null) {
                if (powerPcc != null) {
                    textStatus?.text = "${powerPcc?.deviceName ?: "Unknown"}: $newDeviceState"
                } else {
                    textStatus?.text =
                        "Power meter not connected." // powerPcc が null の場合のエラーメッセージ
                }
            } else {
                textStatus?.text = "Device state is null." // newDeviceState が null の場合のエラーメッセージ
            }
        }
    }

    private lateinit var powerManager: PowerManager
    private var wakeLock: PowerManager.WakeLock? = null

    @SuppressLint("MissingInflatedId")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Configuration.getInstance().userAgentValue = packageName
        setContentView(R.layout.activity_main)

        val sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
//       orientationSensorManager = GetSmartphoneAttitude(sensorManager, this)

//        orientationSensorManager.startListening()

        agoraVoiceManager = AgoraVoiceManager(this@MainActivity, this@MainActivity)
        checkAndRequestPermissions()

        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager

        if (wakeLock == null) {
            wakeLock = powerManager.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ON_AFTER_RELEASE,
                "YourApp:KeepScreenOn"
            )
        }
        wakeLock?.acquire()

        // 常に画面を明るく保つ (WindowManager フラグを使用する代替手段 - より推奨)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

    //    altText = findViewById(R.id.alt)
        airspeedText = findViewById(R.id.airspeed)
        pitchText = findViewById(R.id.pitch)
//        rollText = findViewById(R.id.roll)
//        azimuthText = findViewById(R.id.azimuth)
        rudText = findViewById(R.id.rud)
        eleText = findViewById(R.id.ele)
        tempText = findViewById(R.id.temp)
        powerText = findViewById(R.id.power)
//        cadenceText = findViewById(R.id.cadence)
        elapsedTimeTextView = findViewById(R.id.timeElapsedTextview)
        distanceTextview = findViewById(R.id.distanceTextview)
//        attitudeIndicatorView = findViewById(R.id.attitudeIndicatorView)
        altGraphView = findViewById(R.id.altGraphView)
//        powerGraphView = findViewById(R.id.powerGraphView)
        textStatus = findViewById(R.id.status)
        speedvectorview = findViewById(R.id.SpeedVectorView)

        val startButton: Button = findViewById(R.id.button1)
        val stopButton: Button = findViewById(R.id.button2)
//        val resetButton: Button = findViewById(R.id.button3)
//        val saveButton: Button = findViewById(R.id.button4)
        val resetElevatorButton: Button = findViewById(R.id.button5)
        val resetRudderButton: Button = findViewById(R.id.button6)
//        val resetPitchButton: Button = findViewById(R.id.button7)
//        val resetRollButton: Button = findViewById(R.id.button8)
//        val resetAltButton: Button = findViewById(R.id.button9)

        sensorDataUploader = SensorDataUploader(applicationContext)
        sensorDataUploader.setSensorValueProvider(this)

        startButton.setOnClickListener {
            mapView.overlays.add(polyline)
            if (!isRunning) {
                startTime = System.currentTimeMillis()
                isRunning = true
                handler.post(timerRunnable)
                startButton.text = "TRACKING"
                sensorDataUploader.startLogging()
            }
            agoraVoiceManager.initAgoraEngine() // パーミッションがあればSDK初期化
            agoraVoiceManager.joinChannel()
            agoraVoiceManager.startDataSending()
        }

        stopButton.setOnClickListener {
            if (isRunning) {
                isRunning = false
                handler.removeCallbacks(timerRunnable)
                startButton.text = "START"
                sensorDataUploader.stopLogging()
            }
            agoraVoiceManager.leaveChannel()
            agoraVoiceManager.stopDataSending()
            Toast.makeText(this, "start uploading", Toast.LENGTH_SHORT).show()
            sensorDataUploader.closeAndUploadToDrive()
            Toast.makeText(this, "upload successful", Toast.LENGTH_SHORT).show()
            elapsedTimeTextView.text = "00:00"
            distanceTextview.text = "0.00km"
            mapView.overlays.remove(polyline)
        }
/*
        resetButton.setOnClickListener {
            elapsedTimeTextView.text = "00:00"
            distanceTextview.text = "0.00m"
            mapView.overlays.remove(polyline)
        }
        saveButton.setOnClickListener {
            Toast.makeText(this, "start uploading", Toast.LENGTH_SHORT).show()
            sensorDataUploader.closeAndUploadToDrive()
            Toast.makeText(this, "upload successful", Toast.LENGTH_SHORT).show()
        }
*/
        resetElevatorButton.setOnClickListener {
            resetRudderElevator.saveElevator(elevator)
            Toast.makeText(this, "elevator reset", Toast.LENGTH_SHORT).show()
        }

        resetRudderButton.setOnClickListener {
            resetRudderElevator.saveRudder(rudder)
            Toast.makeText(this, "rudder reset", Toast.LENGTH_SHORT).show()
        }

//        resetPitchButton.setOnClickListener {
//            resetRudderElevator.savePitch(pitch)
//            Toast.makeText(this, "pitch reset", Toast.LENGTH_SHORT).show()
//        }

//        resetRollButton.setOnClickListener {
//            resetRudderElevator.saveRoll(roll)
//            Toast.makeText(this, "roll reset", Toast.LENGTH_SHORT).show()
//        }

//        resetAltButton.setOnClickListener {
//            resetRudderElevator.saveAlt(alt)
//            Toast.makeText(this, "alt reset", Toast.LENGTH_SHORT).show()
//        }

        checkPermissions()

        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0, 0f, this)
            locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 0, 0f, this)
        } else {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), LOCATION_PERMISSION_REQUEST_CODE)
        }

        mapView = findViewById(R.id.mapView)
        mapView.setTileSource(TileSourceFactory.MAPNIK)
        mapView.setBuiltInZoomControls(true)
        mapView.setMultiTouchControls(true)
        mapView.controller.setZoom(12.0) // 初期ズームレベル

        polyline = Polyline(mapView)
        polyline.color = Color.RED
        polyline.width = 5f

        addPylon(mapView, 35.294230, 136.254344, "P点", "プラットホーム")
        addPylon(mapView, 35.368138, 136.174102, "T点", "竹島側ポイント")
        addPylon(mapView, 35.274218, 136.136190, "O点", "沖島側ポイント")
        addPylon(mapView, 35.297069, 136.243910, "1km", "1km先パイロン")
        addIslands(mapView, 35.298151695823215, 136.17830990038655, "多景島", "Takeshima")
        addIslands(mapView, 35.42400241820458, 136.14374669333162, "竹生島", "Chikubu-jima")
        addIslands(mapView, 35.208716491089156, 136.06395470807868, "沖島", "Okinoshima")
        addelevatortower(mapView, 35.29666611837718, 136.2797522368249, "エレベータ塔", "Elevator Tower")
        addIbuki(mapView, 35.4307051776321, 136.40850510258204, "Ibuki", "Ibuki")
        addAgagami(mapView, 35.23512529647162, 136.19781616158707, "Agagami", "Agagami")
        addHotel(mapView, 35.31575404484838, 136.26618702533327, "Hotel", "Hotel")
        drawLineBetweenTwoPoints(mapView, 35.294230, 136.254344, 35.300501, 136.233816, Color.BLUE, 5.0f)
        drawLineBetweenTwoPoints(mapView, 35.300501, 136.233816, 35.368138, 136.174102, Color.BLUE, 5.0f)
        drawLineBetweenTwoPoints(mapView, 35.300501, 136.233816, 35.274218, 136.136190, Color.BLUE, 5.0f)
//        mapView.overlays.add(polyline)

        val originalDrawable = ContextCompat.getDrawable(this, R.drawable.custom_marker)
        if (originalDrawable is BitmapDrawable) {
            val originalBitmap = originalDrawable.bitmap
            val newWidth = (originalBitmap.width * 0.01).toInt() // 例：60% の幅
            val newHeight = (originalBitmap.height * 0.01).toInt() // 例：60% の高さ
            val scaledBitmap = Bitmap.createScaledBitmap(originalBitmap, newWidth, newHeight, true)
            scaledDrawable = BitmapDrawable(resources, scaledBitmap)
        }

        usbListener.setUsbDataListener(this) // リスナーをセット
        usbListener.registerReceiver(this) // USBパーミッションを監視

        resetRudderElevator = ResetRudderElevator(this)
        elezero = resetRudderElevator.getElevator()
        rudzero = resetRudderElevator.getRudder()
//        pitchzero = resetRudderElevator.getPitch()
//        rollzero = resetRudderElevator.getRoll()
//        altzero = resetRudderElevator.getAlt()

    }

    public override fun onResume(){
        super.onResume()
        usbListener.registerReceiver(this) // ブロードキャスト受信登録
        usbListener.connectUsb(this) // USB接続処理
        usbListener.setUsbDataListener(this)
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED && ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            // TODO: Consider calling
            //    ActivityCompat#requestPermissions
            // here to request the missing permissions, and then overriding
            //   public void onRequestPermissionsResult(int requestCode, String[] permissions,
            //                                          int[] grantResults)
            // to handle the case where the user grants the permission. See the documentation
            // for ActivityCompat#requestPermissions for more details.
            return
        }
        locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1, 0f, this)
        locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 1, 0f, this)
        mapView.onResume()

//        orientationSensorManager.startListening()
    }

    override fun onPause(){
        super.onPause()
        mapView.onPause()
//        locationManager.removeUpdates(this)

//        orientationSensorManager.stopListening()
    }

    override fun onDestroy() {
        super.onDestroy()
        powerPcc?.releaseAccess()
        powerPcc = null
        releaseHandle?.close()
        agoraVoiceManager.release() // SDKリソースを解放
    }
/*
    override fun onOrientationChanged(azimuth2: Float, pitch2: Float, roll2: Float) {
        pitch3 = pitch2
        roll3 = roll2
        azimuth3 = azimuth2
        pitch3 -= pitchzero
        roll3 -= rollzero

        attitudeIndicatorView.updateADI(pitch, roll)
        runOnUiThread {
            myLocationMarker?.rotation = -azimuth // 方位角を適用
            mapView.invalidate() // 地図を再描画
        }
    }
*/
    // onSensorNotAvailableメソッドも正しく実装されていることを確認
//    override fun onSensorNotAvailable() {

//    }

    private fun hasAllRequiredPermissions(): Boolean {
        return REQUIRED_PERMISSIONS.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun checkAndRequestPermissions() {
        if (hasAllRequiredPermissions()) {
            // すべてのパーミッションが既に許可されている場合、SDKを初期化
            Log.d("MainActivity", "すべての必要な権限が既に許可されています。Agora SDKを初期化します。")
            agoraVoiceManager.initAgoraEngine()
        } else {
            // 許可されていないパーミッションがあれば要求
            Log.d("MainActivity", "必要な権限が不足しています。パーミッションを要求します。")
            ActivityCompat.requestPermissions(
                this,
                REQUIRED_PERMISSIONS, // 必要なすべてのパーミッションをまとめて要求
                PERMISSION_REQ_ID
            )
        }
    }

    // パーミッション要求の結果を受け取るコールバック
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults) // 親クラスのメソッドを呼び出す

        if (requestCode == PERMISSION_REQ_ID) {
            // リクエストされたすべてのパーミッションが許可されたか確認
            if (grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
                Log.d("MainActivity", "onRequestPermissionsResult: すべての必要な権限が許可されました。Agora SDKを初期化します。")
                agoraVoiceManager.initAgoraEngine() // ここでSDKを初期化
                Toast.makeText(this, "すべての必要な権限が許可されました。", Toast.LENGTH_SHORT).show()
            } else {
                Log.w("MainActivity", "onRequestPermissionsResult: 必要な権限の一部または全てが拒否されました。")
                Toast.makeText(this, "必要な権限が拒否されました。音声通話機能は制限されます。", Toast.LENGTH_LONG).show()

                // オプション：ユーザーが「今後表示しない」を選択して拒否した場合のハンドリング
                // 各危険なパーミッションについて個別にチェックするのがより丁寧です
                if (!ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.RECORD_AUDIO)) {
                    // ユーザーがマイク権限を「今後表示しない」を選択して永続的に拒否した場合
                    Log.d("MainActivity", "マイク権限が永続的に拒否されました。設定画面へ誘導します。")
                    Toast.makeText(this, "マイク権限が永続的に拒否されました。設定から許可してください。", Toast.LENGTH_LONG).show()

                    // アプリ設定画面への誘導
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    val uri = Uri.fromParts("package", packageName, null)
                    intent.data = uri
                    startActivity(intent)
                }
            }
        }
    }



    override fun onDataReceived(data: String) {
        val values = data.split(",")

        if (values.size >= 10) {
            try {
                alt = values[0].toFloat() // Float型に変換
                speed = values[1].toFloat()   // Float型に変換
                pitch = values[2].toFloat() // Float型に変換
                roll = values[3].toFloat() // Float型に変換
                azimuth = values[4].toFloat() // Float型に変換
                rudder = -0.16f *(values[5].toFloat()) // Float型に変換
                elevator = -0.25f * (values[6].toFloat()) // Float型に変換
                temperature = values[7].toFloat() // Float型に変換
                humidity = values[8].toFloat() // Float型に変換
                pressure = values[9].toFloat() // Float型に変換
//                latitude = values[10].toDouble()
//                longitude = values[11].toDouble()

                rudmodified = rudder - rudzero
                elemodified = elevator - elezero


                runOnUiThread {
                    // 表示を更新
//                    altText.text = "$alt"
                    airspeedText.text = "$speed"
                    pitchText.text = "${pitch * -1}"
//                    rollText.text = "ROLL : $roll deg"
//                    azimuthText.text = "AZIMUTH : $azimuth deg"
                    rudText.text = "$rudmodified"
                    eleText.text = "$elemodified"
                    tempText.text = "$temperature ℃"

                    myLocationMarker?.rotation = -1*azimuth // 方位角を適用
                    mapView.invalidate() // 地図を再描画
/*
                    if (alt < 1) {
                        altText.setTextColor(Color.RED) // 正の値の場合は緑色
                    } else if (alt > 10) {
                        altText.setTextColor(Color.RED) // 負の値の場合は赤色
                    } else {
                        altText.setTextColor(Color.WHITE) // 0の場合は黒色
                    }
*/
                }
//                attitudeIndicatorView.updateADI(pitch, roll)
                altGraphView.updateALT(alt)

            } catch (e: NumberFormatException) {
                // 数値に変換できない場合の処理
//                altText.text = "データ形式エラー"
                Log.e("onDataReceived", "数値変換エラー: ${e.message}")
            }
        } else {
//            altText.text = "データ不足"
            Log.e("onDataReceived", "データ不足: ${data}")
        }
    }


/*
    override fun onDataReceived(data: String) {
        val values = data.split(",")

        if (values.size >= 12) {
            try {
                alt = values[0].toFloat()
                speed = values[1].toFloat()
                pitch = values[2].toFloat()
                roll = values[3].toFloat()
                azimuth = values[4].toFloat()
                rudder = values[5].toFloat()
                elevator = values[6].toFloat()
                temperature = values[7].toFloat()
                humidity = values[8].toFloat()
                pressure = values[9].toFloat()
                latitude = values[10].toDouble() // クラス変数に緯度を保存
                longitude = values[11].toDouble() // クラス変数に経度を保存

                Log.d("DataReceive", "Parsed Lat: $latitude, Lon: $longitude")

                rudmodified = rudder - rudzero
                elemodified = elevator - elezero

                // マイコンから受け取った緯度と経度で現在のLocationオブジェクトを構築
                // これが地図更新の基準となります。
                val currentActualLocation = Location("MicrocontrollerProvider").apply {
                    this.latitude = latitude
                    this.longitude = longitude
                    this.time = System.currentTimeMillis() // **重要：現在時刻を設定**
                    // 必要であれば、高度、速度、方位角もLocationオブジェクトに含める
//                    this.altitude = alt.toDouble() // altを高度として設定
//                    this.speed = speed             // speedを速度として設定
                    this.bearing = azimuth.toFloat() // azimuthを方位角として設定
                }

                runOnUiThread {
                    // GeoPoint を作成し、地図の中心を現在の位置に設定
                    val currentPoint = GeoPoint(currentActualLocation.latitude, currentActualLocation.longitude)
                    mapView.controller.animateTo(currentPoint) // 地図の中心をアニメーション

                    // マーカーの初期化と追加（初回のみ）
                    if (myLocationMarker == null) {
                        myLocationMarker = Marker(mapView)
                        myLocationMarker?.icon = scaledDrawable // scaledDrawable は別途定義されているものとします
                        myLocationMarker?.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        mapView.overlays.add(myLocationMarker)
                    }
                    // マーカーの位置更新
                    myLocationMarker?.position = currentPoint
                    // マーカーの回転
                    myLocationMarker?.rotation = -azimuth // 方位角を適用（OSMDroidの回転方向による）

                    // 走行中フラグ (isRunning) に基づく処理
                    if (isRunning) {
                        if (previousLocation != null) {
                            // 距離計算（LocationオブジェクトのdistanceToを使用）
                            val distance = currentActualLocation.distanceTo(previousLocation!!)
                            totalDistance += distance.toInt()
                            distanceTextview?.text = String.format("%.2f m", totalDistance)
                        } else {
                            // 最初の位置情報を受信した場合の処理
                            totalDistance = 0.0f
                            distanceTextview?.text = String.format("%.2f m", totalDistance)
                        }
                        // ポリラインに点を追加
                        polyline.addPoint(currentPoint)
                        // 現在の位置を前の位置として保存
                        previousLocation = currentActualLocation
                    } else {
                        // isRunning が false の場合、前の位置をリセット
                        previousLocation = null
                    }

                    // 地図を再描画
                    mapView.invalidate()

                    // その他のUI表示更新
                    altText.text = "$alt"
                    airspeedText.text = "$speed"
                    rudText.text = "RUD : $rudmodified °"
                    eleText.text = "ELE : $elemodified °"
                    tempText.text = "$temperature ℃"

                    // alt の値に応じてテキストの色を変更
                    if (alt < 1f || alt > 10f) { // Float型との比較なので、fを付けた方が安全
                        altText.setTextColor(Color.RED)
                    } else {
                        altText.setTextColor(Color.WHITE)
                    }
                }

                // attitudeIndicatorView の更新はUIスレッドでなくても良い場合がありますが、
                // UI要素であれば runOnUiThread 内に移動する方が安全です。
                attitudeIndicatorView.updateADI(pitch, roll)

            } catch (e: NumberFormatException) {
                runOnUiThread {
                    altText.text = "データ形式エラー"
                }
                Log.e("onDataReceived", "数値変換エラー: ${e.message}", e)
            } catch (e: IndexOutOfBoundsException) {
                runOnUiThread {
                    altText.text = "データ要素不足"
                }
                Log.e("onDataReceived", "データ要素不足エラー: ${e.message}", e)
            }
        } else {
            runOnUiThread {
                altText.text = "データ不足"
            }
            Log.e("onDataReceived", "データ不足: $data")
        }
    }
*/
    override fun onUsbError(error: String) {
        // Handle USB errors (e.g., show a Toast)
        Toast.makeText(this, error, Toast.LENGTH_SHORT).show()
    }

    //Function to check permissions
    private fun checkPermissions() {
        val permissions = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissions.add(Manifest.permission.BLUETOOTH_CONNECT)
            permissions.add(Manifest.permission.BLUETOOTH_SCAN)
        } else {
            permissions.add(Manifest.permission.BLUETOOTH)
        }

        val permissionsToRequest = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }.toTypedArray()

//        startMultiDeviceSearch()
        connectToPowerMeter()

    }

    //Function to start ant+ multi device search
    private fun startMultiDeviceSearch() {
        val deviceTypes = EnumSet.of(DeviceType.BIKE_POWER)
        val searchCallbacks: SearchCallbacks = object : SearchCallbacks {
            override fun onDeviceFound(deviceFound: MultiDeviceSearchResult) {
//                connectToPowerMeter(deviceFound)
            }

            override fun onSearchStopped(reason: RequestAccessResult) {
                runOnUiThread {
                    val errorMessage = when (reason) {
                        RequestAccessResult.CHANNEL_NOT_AVAILABLE -> "ANT+ channel not available."
                        RequestAccessResult.OTHER_FAILURE -> "ANT+ search failed: Other failure."
                        else -> "ANT+ search stopped: $reason"
                    }
                    Toast.makeText(this@MainActivity, errorMessage, Toast.LENGTH_SHORT).show()
                }
            }

            override fun onSearchStarted(supportsRssi: MultiDeviceSearch.RssiSupport) {
                // 検索開始時に実行したい処理をここに記述します
                runOnUiThread {
                    Toast.makeText(this@MainActivity, "ANT+ search started...", Toast.LENGTH_SHORT).show()
                }
                Log.d("MainActivity", "ANT+ Search Started. RSSI Support: $supportsRssi")
            }

        }

        multiDeviceSearch = MultiDeviceSearch(this, deviceTypes, searchCallbacks)
    }

    //Function to connect to power meter and receive power and cadence
    private fun connectToPowerMeter() {
//        Log.d("MainActivity", "connectToPowerMeter() called for device ID: ${deviceFound.antDeviceNumber}")
        val calculatedPowerReceiver =
            object : AntPlusBikePowerPcc.ICalculatedPowerReceiver {
                override fun onNewCalculatedPower(
                    estTimestamp: Long,
                    eventFlags: EnumSet<EventFlag>?,
                    dataSource: AntPlusBikePowerPcc.DataSource,
                    calculatedPower: BigDecimal
                ) {
                    power = calculatedPower.toFloat()
                    intPower = power.toInt()
//                    powerGraphView.updatePowerGraph(power)
                    runOnUiThread {
                        powerText?.text = "$intPower"
                    }
                }
            }

        val calculatedCadenceReceiver =
            object : AntPlusBikePowerPcc.ICalculatedCrankCadenceReceiver {
                override fun onNewCalculatedCrankCadence(
                    estTimestamp: Long,
                    eventFlags: EnumSet<EventFlag>?,
                    dataSource: AntPlusBikePowerPcc.DataSource,
                    calculatedCrankCadence: BigDecimal
                ) {
                    cadence = calculatedCrankCadence.toFloat()
                    intCadence = cadence.toInt()
                    runOnUiThread {
//                        cadenceText?.text = "$intCadence"
                    }
                }
            }

        val accessResultReceiver =
            IPluginAccessResultReceiver<AntPlusBikePowerPcc> { result, resultCode, initialDeviceState ->
                runOnUiThread {
                    if (resultCode == RequestAccessResult.SUCCESS) {
                        this@MainActivity.powerPcc = result
                        powerPcc?.subscribeCalculatedPowerEvent(calculatedPowerReceiver)
                        powerPcc?.subscribeCalculatedCrankCadenceEvent(calculatedCadenceReceiver)
                        Toast.makeText(this@MainActivity, "Connected to Power Meter", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this@MainActivity, "Connection failed: $resultCode, ${resultCode.name}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        //Requesting ant+ plugin service
        Log.d("MainActivity", "Calling AntPlusBikePowerPcc.requestAccess()")
        releaseHandle=AntPlusBikePowerPcc.requestAccess(
            this,
            61816,
            6, // 最初に見つかったデバイスに接続
//            6, // 近接検索なし
            accessResultReceiver,
            stateReceiver
        )
        Log.d("MainActivity", "AntPlusBikePowerPcc.requestAccess() returned")
    }

    override fun onLocationChanged(location : Location) {
        // 現在の位置情報をGeoPointに変換
        val currentPoint = GeoPoint(location.latitude, location.longitude)

        // マーカーがまだ初期化されていない場合、初期化して地図に追加
        // これは一度だけ行う処理なので、精度チェックの外側で問題ありません
        if (myLocationMarker == null) {
            myLocationMarker = Marker(mapView)
            myLocationMarker?.icon = scaledDrawable // マーカーアイコンを設定
            myLocationMarker?.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER) // マーカーのアンカーポイントを設定
            mapView.overlays.add(myLocationMarker) // 地図のオーバーレイにマーカーを追加
        }

        // **精度によるフィルタリングのしきい値**
        // 例えば、精度が10メートル以内であればその位置情報を有効と判断する
        val ACCURACY_THRESHOLD_METERS = 10.0f // この値を調整して、適切な精度を設定してください

        // 位置情報が指定された精度しきい値よりも良い場合のみ処理を進める
        if (location.accuracy < ACCURACY_THRESHOLD_METERS) {
            // **変更点: マーカーの位置更新も精度チェックの内側に移動**
            myLocationMarker?.position = currentPoint // マーカーの位置を現在のGPS位置に更新

            // 地図の中心を現在の位置にアニメーション
            mapView.controller.animateTo(currentPoint)

            // 速度ベクトルビューの方位を更新 (精度が良い場合のみ)
            speedvectorview.updateBearing(location.bearing)

            // 追跡が実行中の場合のみ、距離計算とポリライン描画のロジックを適用
            if (isRunning) {
                // 前回の位置情報が存在する場合（2回目以降の位置情報受信）
                if (previousLocation != null) {
                    val distance = location.distanceTo(previousLocation!!) // 現在の位置と前回の位置間の距離を計算（メートル単位）
                    val timeElapsedSeconds = (location.elapsedRealtimeNanos - previousLocation!!.elapsedRealtimeNanos) / 1_000_000_000.0f
                    if (timeElapsedSeconds > 0) distance / timeElapsedSeconds else 0.0f

                    // 距離計算とポリライン描画は、精度が良い位置情報に対して実行
                    totalDistance += distance // 有効な距離のみ加算
                    runOnUiThread {
                        distanceTextview?.text = String.format("%.2f km", totalDistance/1000)
                    }
                    polyline.addPoint(currentPoint) // 有効な移動点のみポリラインに追加

                    // 緯度と経度は常に最新の位置で更新
                    latitude = location.latitude
                    longitude = location.longitude
                    // 現在の位置を次の計算のためにpreviousLocationとして保存
                    previousLocation = location
                } else {
                    // 最初の位置情報を受信した場合の処理 (previousLocation の初期化)
                    previousLocation = location // 最初の位置をpreviousLocationとして設定
                    totalDistance = 0.0f // 総距離をリセット
                    latitude = location.latitude // 初期位置の緯度を設定
                    longitude = location.longitude // 初期位置の経度を設定

                    runOnUiThread {
                        distanceTextview?.text = String.format("%.2f m", totalDistance)
                    }
                    // 最初の点は、追跡の開始地点として常にポリラインに追加
                    polyline.addPoint(currentPoint)
                }
            } else {
                // isRunning が false の場合（追跡が停止している場合）、
                // previousLocation を null にリセットして状態をクリア
                previousLocation = null
            }

            // GPSから取得した現在の速度 (メートル/秒)
            val geospeed = location.getSpeed()

            // 方位が利用可能で、かつ速度がある程度（例えば1m/s以上）ある場合のみ、速度ベクトルの方位を更新
            if (location.hasBearing() && geospeed > 1) {
                speedvector = location.getBearing() // 北を0度とする方位角
            } else {
                speedvector = 0f // それ以外の場合は方位を0にリセット
            }

        } else {
            // 精度が悪い場合は、地図の中心移動、マーカーの位置更新、距離計算、速度の方向計算を行わない
            // このブロックに入った場合、myLocationMarker?.position も更新されないため、
            // マーカーは最後に精度が良かった場所にとどまります。

            // オプション: 精度が悪い場合は previousLocation を null にリセットすることで、
            // 精度が回復した際に距離計算がリセットされ、不連続な計算を防ぐことができます。
            // previousLocation = null
        }

        mapView.invalidate() // 地図を再描画して、マーカーやポリラインの変更を反映
    }

    fun drawLineBetweenTwoPoints(
        mapView: MapView,
        startLatitude: Double,
        startLongitude: Double,
        endLatitude: Double,
        endLongitude: Double,
        lineColor: Int,
        lineWidth: Float
    ): Polyline {

        // GeoPointオブジェクトを作成
        val startPoint = GeoPoint(startLatitude, startLongitude)
        val endPoint = GeoPoint(endLatitude, endLongitude)

        // Polylineオブジェクトを作成
        val polyline = Polyline()

        // 線の色と太さを設定
        polyline.color = lineColor
        polyline.width = lineWidth

        // 線の頂点リストを作成し、追加
        val points = ArrayList<GeoPoint>()
        points.add(startPoint)
        points.add(endPoint)
        polyline.setPoints(points)

        // MapViewのオーバーレイに追加
        mapView.overlayManager.add(polyline)

        // MapViewを再描画して線を表示
        mapView.invalidate()

        return polyline
    }

    private fun addPylon(mapView: MapView?, latitude: Double, longitude: Double, title: String, snippet: String) {
        if (mapView == null) return

        val point = GeoPoint(latitude, longitude)
        val marker = Marker(mapView)
        marker.position = point
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)

        // マーカーアイコンの設定 (res/drawableフォルダに画像を入れてください。例: my_marker_icon.png)
        val originalDrawable: Drawable? = ContextCompat.getDrawable(this, R.drawable.pylon)

        if (originalDrawable is BitmapDrawable) {
            val originalBitmap = originalDrawable.bitmap
            val newWidth = (originalBitmap.width * 0.015).toInt() // 例：60% の幅
            val newHeight = (originalBitmap.height * 0.02).toInt() // 例：60% の高さ
            val scaledBitmap = Bitmap.createScaledBitmap(originalBitmap, newWidth, newHeight, true)
            scaledDrawable = BitmapDrawable(resources, scaledBitmap)
        }

        marker.icon = scaledDrawable

        marker.title = title
        marker.snippet = snippet

        marker.setOnMarkerClickListener { marker, mapView ->
            marker.showInfoWindow()
            true
        }

        mapView.overlayManager.add(marker)
        mapView.invalidate()
    }

    private fun addelevatortower(mapView: MapView?, latitude: Double, longitude: Double, title: String, snippet: String) {
        if (mapView == null) return

        val point = GeoPoint(latitude, longitude)
        val marker = Marker(mapView)
        marker.position = point
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)

        // マーカーアイコンの設定 (res/drawableフォルダに画像を入れてください。例: my_marker_icon.png)
        val originalDrawable: Drawable? = ContextCompat.getDrawable(this, R.drawable.katakana_04_e)

        if (originalDrawable is BitmapDrawable) {
            val originalBitmap = originalDrawable.bitmap
            val newWidth = (originalBitmap.width * 0.1).toInt() // 例：60% の幅
            val newHeight = (originalBitmap.height * 0.1).toInt() // 例：60% の高さ
            val scaledBitmap = Bitmap.createScaledBitmap(originalBitmap, newWidth, newHeight, true)
            scaledDrawable = BitmapDrawable(resources, scaledBitmap)
        }

        marker.icon = scaledDrawable

        marker.title = title
        marker.snippet = snippet

        marker.setOnMarkerClickListener { marker, mapView ->
            marker.showInfoWindow()
            true
        }

        mapView.overlayManager.add(marker)
        mapView.invalidate()
    }

    private fun addIbuki(mapView: MapView?, latitude: Double, longitude: Double, title: String, snippet: String) {
        if (mapView == null) return

        val point = GeoPoint(latitude, longitude)
        val marker = Marker(mapView)
        marker.position = point
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)

        // マーカーアイコンの設定 (res/drawableフォルダに画像を入れてください。例: my_marker_icon.png)
        val originalDrawable: Drawable? = ContextCompat.getDrawable(this, R.drawable.katakana_02_i)

        if (originalDrawable is BitmapDrawable) {
            val originalBitmap = originalDrawable.bitmap
            val newWidth = (originalBitmap.width * 0.1).toInt() // 例：60% の幅
            val newHeight = (originalBitmap.height * 0.1).toInt() // 例：60% の高さ
            val scaledBitmap = Bitmap.createScaledBitmap(originalBitmap, newWidth, newHeight, true)
            scaledDrawable = BitmapDrawable(resources, scaledBitmap)
        }

        marker.icon = scaledDrawable

        marker.title = title
        marker.snippet = snippet

        marker.setOnMarkerClickListener { marker, mapView ->
            marker.showInfoWindow()
            true
        }

        mapView.overlayManager.add(marker)
        mapView.invalidate()
    }

    private fun addAgagami(mapView: MapView?, latitude: Double, longitude: Double, title: String, snippet: String) {
        if (mapView == null) return

        val point = GeoPoint(latitude, longitude)
        val marker = Marker(mapView)
        marker.position = point
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)

        // マーカーアイコンの設定 (res/drawableフォルダに画像を入れてください。例: my_marker_icon.png)
        val originalDrawable: Drawable? = ContextCompat.getDrawable(this, R.drawable.katakana_01_a)

        if (originalDrawable is BitmapDrawable) {
            val originalBitmap = originalDrawable.bitmap
            val newWidth = (originalBitmap.width * 0.1).toInt() // 例：60% の幅
            val newHeight = (originalBitmap.height * 0.1).toInt() // 例：60% の高さ
            val scaledBitmap = Bitmap.createScaledBitmap(originalBitmap, newWidth, newHeight, true)
            scaledDrawable = BitmapDrawable(resources, scaledBitmap)
        }

        marker.icon = scaledDrawable

        marker.title = title
        marker.snippet = snippet

        marker.setOnMarkerClickListener { marker, mapView ->
            marker.showInfoWindow()
            true
        }

        mapView.overlayManager.add(marker)
        mapView.invalidate()
    }

    private fun addHotel(mapView: MapView?, latitude: Double, longitude: Double, title: String, snippet: String) {
        if (mapView == null) return

        val point = GeoPoint(latitude, longitude)
        val marker = Marker(mapView)
        marker.position = point
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)

        // マーカーアイコンの設定 (res/drawableフォルダに画像を入れてください。例: my_marker_icon.png)
        val originalDrawable: Drawable? = ContextCompat.getDrawable(this, R.drawable.hotel)

        if (originalDrawable is BitmapDrawable) {
            val originalBitmap = originalDrawable.bitmap
            val newWidth = (originalBitmap.width * 0.06).toInt() // 例：60% の幅
            val newHeight = (originalBitmap.height * 0.06).toInt() // 例：60% の高さ
            val scaledBitmap = Bitmap.createScaledBitmap(originalBitmap, newWidth, newHeight, true)
            scaledDrawable = BitmapDrawable(resources, scaledBitmap)
        }

        marker.icon = scaledDrawable

        marker.title = title
        marker.snippet = snippet

        marker.setOnMarkerClickListener { marker, mapView ->
            marker.showInfoWindow()
            true
        }

        mapView.overlayManager.add(marker)
        mapView.invalidate()
    }


    private fun addIslands(mapView: MapView?, latitude: Double, longitude: Double, title: String, snippet: String) {
            if (mapView == null) return

            val point = GeoPoint(latitude, longitude)
            val marker = Marker(mapView)
            marker.position = point
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)

            // マーカーアイコンの設定 (res/drawableフォルダに画像を入れてください。例: my_marker_icon.png)
            val originalDrawable: Drawable? = ContextCompat.getDrawable(this, R.drawable.islands)

            if (originalDrawable is BitmapDrawable) {
                val originalBitmap = originalDrawable.bitmap
                val newWidth = (originalBitmap.width * 0.03).toInt() // 例：60% の幅
                val newHeight = (originalBitmap.height * 0.03).toInt() // 例：60% の高さ
                val scaledBitmap =
                    Bitmap.createScaledBitmap(originalBitmap, newWidth, newHeight, true)
                scaledDrawable = BitmapDrawable(resources, scaledBitmap)
            }

        marker.icon = scaledDrawable

        marker.title = title
        marker.snippet = snippet

        marker.setOnMarkerClickListener { marker, mapView ->
            marker.showInfoWindow()
            true
        }

        mapView.overlayManager.add(marker)
        mapView.invalidate()
    }



    companion object {
        private const val LOCATION_PERMISSION_REQUEST_CODE = 123

        // GPSドリフトによる微小な移動を距離加算から除外するための最小速度しきい値 (メートル/秒)
    // この値より低い速度での移動は距離としてカウントされません。
    // アプリケーションの要件に応じて調整してください。
        private const val MIN_SPEED_THRESHOLD_MPS = 0.5f // 例: 0.5 m/s (時速約1.8km)

        // GPSの大きな位置ずれ（ジャンプ）を距離加算から除外するための最大速度しきい値 (メートル/秒)
    // この値より高い速度での移動は、GPSエラーとして無視されます。
    // アプリケーションの要件に応じて調整してください。
        private const val MAX_SPEED_THRESHOLD_MPS = 50.0f // 例: 50 m/s (時速約180km)
    }

    override fun onStop() {
        super.onStop()
        isRunning = false
        handler.removeCallbacks(timerRunnable)
    }

    override fun getSensorValue(): List<String> {
        val timestamp = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        return listOf(
            timestamp,
            elapsedTimeTextView.text.toString(), // テキストの内容を取得
            distanceTextview.text.toString(),    // テキストの内容を取得
            latitude.toString(),
            longitude.toString(),
            alt.toString(),
            speed.toString(),
            power.toString(),
            cadence.toString(),
            (-1*pitch).toString(),
            roll.toString(),
            azimuth.toString(),
            rudmodified.toString(),
            elemodified.toString(),
            temperature.toString(),
            pressure.toString(),
            humidity.toString()
        )
    }

    // UIを更新するヘルパーメソッド (メインスレッドで実行)
    private fun updateUIStatus(status: String) {
        Toast.makeText(this, "status: $status", Toast.LENGTH_SHORT).show()
    }

    // --- AgoraVoiceManager.AgoraEventListener の実装 ---

    override fun onJoinChannelSuccess(channel: String, uid: Int, elapsed: Int) {
        updateUIStatus("チャンネル参加成功: $channel, UID: $uid")
        Toast.makeText(this, "チャンネル参加成功", Toast.LENGTH_SHORT).show()
    }

    override fun onUserOffline(uid: Int, reason: Int) {
        Toast.makeText(this, "ユーザーがオフラインになりました: UID $uid", Toast.LENGTH_SHORT).show()
    }

    override fun onUserMuteAudio(uid: Int, muted: Boolean) {
        Toast.makeText(this, "UID $uid がミュート状態: $muted", Toast.LENGTH_SHORT).show()
    }

    override fun onError(err: Int) {
        updateUIStatus("エラー発生: $err")
        Toast.makeText(this, "エラー: $err", Toast.LENGTH_LONG).show()
        agoraVoiceManager.leaveChannel() // エラー時はチャンネルを離れる
    }

    override fun onLogMessage(message: String) {
        // AgoraVoiceManagerからの内部メッセージをToastで表示
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}