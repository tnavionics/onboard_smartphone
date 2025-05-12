package com.example.navi26

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.apache.poi.ss.usermodel.Workbook
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import com.google.api.client.http.FileContent
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.model.FileList
import com.google.api.services.drive.model.File as DriveFile
import com.google.auth.oauth2.ServiceAccountCredentials
import com.google.auth.http.HttpCredentialsAdapter
import java.util.Timer
import kotlin.concurrent.schedule

class SensorDataUploader(private val context: Context) {

    private val handler = Handler(Looper.getMainLooper())
    private var isLogging = false
    private var rowNum = 0
    private var workbook: Workbook? = null
    private var sheet: org.apache.poi.ss.usermodel.Sheet? = null
    private val fileName = "flight_log_${LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))}.xlsx"
    private val localFile: File = File(context.getExternalFilesDir(null), fileName)
    private var timer: Timer? = null

    private val sensorHeaders = listOf(
        "Timestamp", "Elapsedtime", "Distance", "Latitude", "Longitude", "Altitude",
        "Speed", "Power", "Cadence", "Pitch", "Roll", "Azimuth", "Rudder",
        "Elevator", "Temperature", "Pressure", "Humidity"
    )

    fun startLogging() {
        if (!isLogging) {
            isLogging = true
            workbook = XSSFWorkbook()
            sheet = workbook?.createSheet("SensorData")
            rowNum = 0 // 開始時にリセット
            val headerRow = sheet?.createRow(rowNum++)
            sensorHeaders.forEachIndexed { index, header ->
                headerRow?.createCell(index)?.setCellValue(header)
            }
            // handler.post(loggingRunnable) // handler.postDelayed を使用しているので不要

            // Timer を使用して定期的にログ記録
            timer = Timer()
            timer?.schedule(0, 1000) { // 0ms遅延で開始、1000ms間隔
                sensorValueProvider?.getSensorValue()?.let { sensorData ->
                    // UIスレッドで Excel 書き込みを行う必要がある場合は handler.post を使用
                    handler.post {
                        writeToExcel(sensorData)
                    }
                }
            }

            Log.d("SensorUploader", "Logging started.")
        }
    }

    fun stopLogging() {
        isLogging = false
        Log.d("SensorUploader", "Logging stopped, preparing for upload to Drive.")
    }

    private fun writeToExcel(data: List<String>) {
        sheet?.let { sh ->
            val row = sh.createRow(rowNum++)
            data.forEachIndexed { index, value ->
                row.createCell(index)?.setCellValue(value)
            }
        }
    }

    fun closeAndUploadToDrive() {
        workbook?.let { wb ->
            try {
                val outputStream = FileOutputStream(localFile)
                wb.write(outputStream)
                wb.close()
                outputStream.close()
                Log.d("SensorUploader", "Excel file saved locally: ${localFile.absolutePath}")

                val driveService = createDriveService(context)
                uploadFileToDriveInternal(driveService, localFile, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
            } catch (e: IOException) {
                Log.e("SensorUploader", "Error closing or saving Excel: ${e.message}", e)
            }
            workbook = null
            sheet = null
        }
    }

    private fun createDriveService(context: Context): Drive {
        val inputStream = context.assets.open("flightlogs-456316-ac488e92ab5f.json")
        val credentials = ServiceAccountCredentials.fromStream(inputStream)
            .createScoped(listOf("https://www.googleapis.com/auth/drive"))

        val transport = GoogleNetHttpTransport.newTrustedTransport()

        return Drive.Builder(
            transport,
            GsonFactory.getDefaultInstance(),
            HttpCredentialsAdapter(credentials) // ← modern adapter
        ).setApplicationName("Your App Name").build()
    }

    private fun uploadFileToDriveInternal(driveService: Drive, file: File, mimeType: String) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // 1. 'flightlogs' フォルダを検索
                val query = "mimeType='application/vnd.google-apps.folder' and name='flightlogs_2025' and trashed=false"
                val folderListResponse: FileList = driveService.files().list()
                    .setQ(query)
                    .setFields("files(id)")
                    .execute()
                val flightLogsFolder = folderListResponse.files.firstOrNull()

                // 2. フォルダが存在するかどうかで処理を分岐
                val parentId = if (flightLogsFolder != null) {
                    flightLogsFolder.id
                } else {
                    // 'flightlogs' フォルダが存在しない場合は作成
                    val folderMetadata = DriveFile()
                    folderMetadata.name = "flightlogs"
                    folderMetadata.mimeType = "application/vnd.google-apps.folder"
                    val createdFolder = driveService.files().create(folderMetadata)
                        .setFields("id")
                        .execute()
                    createdFolder.id
                }

                // 3. ファイルメタデータを作成し、親フォルダを設定
                val fileMetadata = DriveFile()
                fileMetadata.name = file.name
                fileMetadata.parents = listOf(parentId) // 親フォルダのIDを設定

                val mediaContent = FileContent(mimeType, file)
                val uploadedFile = driveService.files().create(fileMetadata, mediaContent)
                    .setFields("id, parents") // アップロードされたファイルのIDと親フォルダの情報を取得
                    .execute()

                Log.d("DriveUpload", "File uploaded to 'flightlogs'! File ID: ${uploadedFile.id}, Parent IDs: ${uploadedFile.parents}")
                // Toast.makeText(this@YourActivity, "Upload done to flightlogs", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Log.e("DriveUpload", "Upload to 'flightlogs' failed: ${e.message}", e)
            }
        }
    }

    interface SensorValueProvider {
        fun getSensorValue(): List<String>
    }

    private var sensorValueProvider: SensorValueProvider? = null

    fun setSensorValueProvider(provider: SensorValueProvider) {
        this.sensorValueProvider = provider
    }
}

