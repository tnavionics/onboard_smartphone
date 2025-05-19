package com.example.navi26

import android.content.Context
import android.util.Log
// import android.widget.Toast // 必要であれば、ToastはMainActivityで扱うためここでは不要
import io.agora.rtc2.ChannelMediaOptions
import io.agora.rtc2.Constants
import io.agora.rtc2.IRtcEngineEventHandler
import io.agora.rtc2.RtcEngine
import io.agora.rtc2.RtcEngineConfig
import io.agora.rtc2.RtcEngineEx
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable.isActive
import kotlinx.coroutines.delay
import java.nio.ByteBuffer
import kotlinx.coroutines.*

class AgoraVoiceManager(private val mContext: Context, private val mListener: AgoraEventListener) {

    private val TAG = "AgoraVoiceManager"

    // あなたのAgora App IDをここに設定！
    private val APP_ID = "0210dd06c38f47d3a3e4f5ff65b83f82"
    // チャンネル名 - 参加者全員が同じチャンネル名を使う必要があります
    private val CHANNEL_NAME = "bt2026"
    // ユーザーID (任意) - 0はAgoraが割り当てることを意味します
    private val UID = 0
    // トークン (セキュリティ強化のため推奨。本番環境ではサーバーから取得する)
    // 一時的なテストのため、Agora Consoleで生成した一時トークンをここに貼り付けるか、nullにする
    private val TOKEN: String? = null // 例: "007eJx..."

    private var mRtcEngine: RtcEngineEx? = null
    private var mDataStreamId: Int = -1 // データストリームのIDを保持

    private var isSendingData: Boolean = false
    private var sendingJob: Job? = null

    // MainActivityなどへイベントを通知するためのインターフェース
    interface AgoraEventListener {
        fun onJoinChannelSuccess(channel: String, uid: Int, elapsed: Int)
        fun onUserOffline(uid: Int, reason: Int)
        fun onUserMuteAudio(uid: Int, muted: Boolean)
        fun onError(err: Int)
        fun onLogMessage(message: String) // 内部メッセージ（トーストなど）を送信するためのもの
        fun getSensorValue(): List<String> // 現在送信するデータを取得する関数
    }

    /**
     * Agora SDKの初期化
     */
    fun initAgoraEngine() {
        try {
            val config = RtcEngineConfig().apply {
                mAppId = APP_ID
                mEventHandler = mRtcEventHandler
                mContext = this@AgoraVoiceManager.mContext
            }
            mRtcEngine = RtcEngine.create(config) as? RtcEngineEx

            // ローカルオーディオの公開を有効にする (自分の声を相手に送る)
//            mRtcEngine?.enableLocalAudio(true)
            // オーディオルーティングをスピーカーに設定
          mRtcEngine?.setEnableSpeakerphone(true)

            // データストリームを作成
            mDataStreamId = mRtcEngine?.createDataStream(true, true) ?: -1
            if (mDataStreamId < 0) {
                mListener.onLogMessage("データストリームの作成に失敗しました。")
                Log.e(TAG, "Failed to create data stream.")
            } else {
                mListener.onLogMessage("データストリームID: $mDataStreamId")
                Log.d(TAG, "Data stream created with ID: $mDataStreamId")
            }

            mListener.onLogMessage("SDK初期化完了")
            Log.d(TAG, "Agora SDK initialized successfully.")

        } catch (e: Exception) {
            mListener.onLogMessage("SDK初期化エラー: ${e.message}")
            Log.e(TAG, "Agora SDK initialization error: ${e.message}", e)
            // 初期化エラーは致命的であるため、アプリを終了させるなど考慮する
        }
    }

    /**
     * チャンネルに参加
     */
    fun joinChannel() {
        val options = ChannelMediaOptions().apply {
            clientRoleType = Constants.CLIENT_ROLE_BROADCASTER
            channelProfile = Constants.CHANNEL_PROFILE_COMMUNICATION
            publishMicrophoneTrack = true;
        }
        Log.d(TAG, "joinChannel: チャンネル参加処理を開始します。mRtcEngineはnullですか？ ${mRtcEngine == null}") // mRtcEngine の状態をログに出力
        if (mRtcEngine == null) {
            mListener.onLogMessage("SDKが初期化されていません。")
            return
        }
        mRtcEngine?.enableAudio()
        mRtcEngine?.enableLocalAudio(true)
        mRtcEngine?.joinChannel(TOKEN, CHANNEL_NAME, UID, options)
        mListener.onLogMessage("チャンネル参加中: $CHANNEL_NAME")
        Log.d(TAG, "Attempting to join channel: $CHANNEL_NAME")
    }

    /**
     * チャンネルを離脱
     */
    fun leaveChannel() {
        mRtcEngine?.leaveChannel() // NullableなmRtcEngineに対して ?. セーフコールを使用
        mListener.onLogMessage("チャンネルを離れました。")
        Log.d(TAG, "Left channel.")
    }

    /**
     * 1秒ごとにデータを送信する処理を開始
     */
    fun startDataSending() {
        if (!isSendingData && mRtcEngine != null && mDataStreamId != -1) {
            isSendingData = true
            sendingJob = CoroutineScope(Dispatchers.IO).launch {
                while (isActive && isSendingData) {
                    val dataToSend = mListener.getSensorValue()
                    val dataString = dataToSend.joinToString(",")
                    sendData(dataString.toByteArray())
                    delay(1000) // 1秒待つ
                }
            }
            mListener.onLogMessage("データ送信を開始します。")
            Log.d(TAG, "Data sending started.")
        } else if (isSendingData) {
            mListener.onLogMessage("データ送信はすでに開始されています。")
            Log.w(TAG, "Data sending already started.")
        } else {
            mListener.onLogMessage("Agora Engineが初期化されていないか、データストリームが作成されていません。")
            Log.e(TAG, "Agora Engine not initialized or data stream not created.")
        }
    }

    /**
     * 1秒ごとのデータ送信を停止
     */
    fun stopDataSending() {
        isSendingData = false
        sendingJob?.cancel()
        sendingJob = null
        mListener.onLogMessage("データ送信を停止しました。")
        Log.d(TAG, "Data sending stopped.")
    }

    /**
     * データチャンネルを通じてデータを送信 (手動送信用)
     * @param data 送信するバイト配列
     */
    private fun sendData(data: ByteArray) {
        mRtcEngine?.let { engine ->
            if (mDataStreamId != -1) {
                val buffer = ByteBuffer.wrap(data)
                val byteArray = buffer.array() // Convert ByteBuffer to ByteArray
                val ret = engine.sendStreamMessage(mDataStreamId, byteArray)
                if (ret < 0) {
                    mListener.onLogMessage("データ送信に失敗しました: $ret")
                    Log.e(TAG, "Failed to send data: $ret")
                } else {
                    Log.v(TAG, "Data sent (Stream ID: $mDataStreamId): ${String(data)}")
                }
            } else {
                mListener.onLogMessage("データストリームが初期化されていません。")
                Log.e(TAG, "Data stream not initialized.")
            }
        } ?: run {
            mListener.onLogMessage("Agora Engineが初期化されていません。")
            Log.e(TAG, "Agora Engine not initialized.")
        }
    }

    /**
     * SDKリソースの解放 (ActivityのonDestroyなどで呼び出す)
     */
    fun release() {
        mRtcEngine?.let { // mRtcEngineがnullでなければletブロックを実行
            leaveChannel() // チャンネルを離脱してから解放
            RtcEngine.destroy()
            mRtcEngine = null
            Log.d(TAG, "Agora SDK resources released.")
        }
    }

    // Agora イベントハンドラー
    private val mRtcEventHandler = object : IRtcEngineEventHandler() {
        override fun onJoinChannelSuccess(channel: String, uid: Int, elapsed: Int) {
            Log.d(TAG, "onJoinChannelSuccess: channel=$channel, uid=$uid")
            mListener.onJoinChannelSuccess(channel, uid, elapsed)
        }

        override fun onUserOffline(uid: Int, reason: Int) {
            Log.d(TAG, "onUserOffline: uid=$uid, reason=$reason")
            mListener.onUserOffline(uid, reason)
        }

        override fun onUserMuteAudio(uid: Int, muted: Boolean) {
            Log.d(TAG, "onUserMuteAudio: uid=$uid, muted=$muted")
            mListener.onUserMuteAudio(uid, muted)
        }

        override fun onError(err: Int) {
            Log.e(TAG, "onError: err=$err")
            mListener.onError(err)
        }

        // その他のイベントハンドラー (必要に応じて追加)
        // override fun onLeaveChannel(stats: RtcStats?) { ... }
        // override fun onAudioVolumeIndication(speakers: Array<out AudioVolumeInfo>?, totalVolume: Int) { ... }
    }
}