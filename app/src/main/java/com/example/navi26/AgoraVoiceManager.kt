package com.example.navi26

import android.content.Context
import android.util.Log
// import android.widget.Toast // 必要であれば、ToastはMainActivityで扱うためここでは不要
import io.agora.rtc2.ChannelMediaOptions
import io.agora.rtc2.Constants
import io.agora.rtc2.IRtcEngineEventHandler
import io.agora.rtc2.RtcEngine
import io.agora.rtc2.RtcEngineConfig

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

    private var mRtcEngine: RtcEngine? = null

    // MainActivityなどへイベントを通知するためのインターフェース
    interface AgoraEventListener {
        fun onJoinChannelSuccess(channel: String, uid: Int, elapsed: Int)
        fun onUserOffline(uid: Int, reason: Int)
        fun onUserMuteAudio(uid: Int, muted: Boolean)
        fun onError(err: Int)
        fun onLogMessage(message: String) // 内部メッセージ（トーストなど）を送信するためのもの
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
            mRtcEngine = RtcEngine.create(config)

            // ローカルオーディオの公開を有効にする (自分の声を相手に送る)
//            mRtcEngine?.enableLocalAudio(true)
            // オーディオルーティングをスピーカーに設定
          mRtcEngine?.setEnableSpeakerphone(true)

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