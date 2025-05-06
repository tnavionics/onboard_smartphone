package com.example.navi26

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import android.util.Log
import kotlinx.coroutines.* // For background tasks
import java.io.IOException
import com.hoho.android.usbserial.util.SerialInputOutputManager

//object Constants {
//    const val INTENT_ACTION_GRANT_USB = "com.example.orientaition.GRANT_USB" // 例: アプリのパッケージ名 + ".GRANT_USB"
//}

class UsbListener(private val uiScope: CoroutineScope) { // Inject a CoroutineScope

    // USBデータの受信とエラー通知を行うためのインターフェース
    interface UsbDataListener {
        fun onDataReceived(data: String)  // データを受信した際に呼び出される
        fun onUsbError(error: String)  // エラー発生時に呼び出される
    }

    private var usbDataListener: UsbDataListener? = null

    // USBデータリスナーをセットするメソッド
    fun setUsbDataListener(listener: UsbDataListener) {
        usbDataListener = listener
    }

    // USBパーミッションの結果を受け取る BroadcastReceiver
    private val usbPermissionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (Constants.INTENT_ACTION_GRANT_USB == intent.action) {
                val device = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE) as UsbDevice?
                if (intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false) && device != null) {
                    connectUsb(context)  // USB接続を試みる
                } else {
                    usbDataListener?.onUsbError("USB Permission Denied") // パーミッション拒否時のエラー通知
                }
            }
        }
    }

    // 2/24追加　USBデバイスが接続されたことを検知する BroadcastReceiver
    // USBデバイスが新しく接続されたとき、自動的に接続処理を行う
    private val usbAttachedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == UsbManager.ACTION_USB_DEVICE_ATTACHED) {
                connectUsb(context) // USBが接続されたら自動的に接続処理を開始
            }
        }
    }

    // USB関連の BroadcastReceiver を登録
    fun registerReceiver(context: Context) {
        context.registerReceiver(usbPermissionReceiver, IntentFilter(Constants.INTENT_ACTION_GRANT_USB))

        // 2/24追加　USB接続の検知用
        val attachFilter = IntentFilter(UsbManager.ACTION_USB_DEVICE_ATTACHED)
        context.registerReceiver(usbAttachedReceiver, attachFilter) // USB接続監視を追加
    }

    // USB関連の BroadcastReceiver を解除
    fun unregisterReceiver(context: Context) {
        context.unregisterReceiver(usbPermissionReceiver)

        // 2/24追加
        context.unregisterReceiver(usbAttachedReceiver) // USB接続監視を解除
    }

    // USBデバイスとの接続処理を行う
    fun connectUsb(context: Context) {
        val manager = context.getSystemService(Context.USB_SERVICE) as UsbManager
        val availableDrivers = UsbSerialProber.getDefaultProber().findAllDrivers(manager)

        // USBデバイスが見つからなかった場合
        if (availableDrivers.isEmpty()) {
            usbDataListener?.onUsbError("No USB Devices Found")
            return
        }

        val driver = availableDrivers[0]  // 最初に見つかったUSBデバイスを選択
        val device = driver.device

        // USBパーミッションがない場合、リクエストを送信
        if (!manager.hasPermission(device)) {
            val intent = Intent(Constants.INTENT_ACTION_GRANT_USB)
            intent.setPackage(context.packageName)
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_MUTABLE else 0
            val pendingIntent = PendingIntent.getBroadcast(context, 0, intent, flags)

            manager.requestPermission(device, pendingIntent)
            return
        }

        // USBデバイスとの接続を試みる
        val connection = manager.openDevice(device) ?: run {
            usbDataListener?.onUsbError("Failed to open USB Device")  // 接続失敗時のエラー通知
            return
        }

        // USBシリアルポートを取得
        val port = driver.ports[0]

        try {
            // シリアル通信の設定
            port?.open(connection)
            port?.setParameters(115200, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)//arduino uno の場合は9600

            // データの送受信を管理する SerialInputOutputManager を開始
            val ioManager = SerialInputOutputManager(port, object : SerialInputOutputManager.Listener {
                private var buffer = ""

                // USBデバイスから新しいデータを受信したときに呼ばれる
                override fun onNewData(data: ByteArray) {
                    val receivedString = String(data)  // バイトデータを文字列に変換
                    buffer += receivedString  // 受信バッファに追加

                    // 改行が含まれる場合、1行ごとに処理
                    while (buffer.contains("\n")) {
                        val line = buffer.substringBefore("\n")  // 最初の行を取得
                        buffer = buffer.substringAfter("\n")  // バッファを更新

                        if (line.isNotBlank()) {
                            uiScope.launch {
                                usbDataListener?.onDataReceived(line)  // UIにデータを通知
                            }
                        }
                    }
                }

                // USB通信中にエラーが発生した場合に呼ばれる
                override fun onRunError(e: Exception) {
                    uiScope.launch {
                        usbDataListener?.onUsbError("USB Error: ${e.message}")
                    }
                    e.printStackTrace()
                }
            })

            ioManager.start()  // USB通信を開始

        } catch (e: IOException) {
            usbDataListener?.onUsbError("USB Connection Error: ${e.message}")  // エラー通知
            e.printStackTrace()
        } finally {
//            try {
//                port.close()
//                connection.close()
//            } catch (e: IOException) {
//                Log.e("USB", "Error closing port or connection", e)
//            }
        }
    }
}