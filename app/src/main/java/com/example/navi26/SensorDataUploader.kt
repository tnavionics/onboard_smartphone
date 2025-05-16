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
    private var fileName: String = "" // 空で初期化
    private var localFile: File? = null // null許容型に変更
    private var timer: Timer? = null
    private val templateFileName = "template_log.xlsx"

    private val sensorHeaders = listOf(
        "Timestamp", "Elapsedtime", "Distance", "Latitude", "Longitude", "Altitude",
        "Speed", "Power", "Cadence", "Pitch", "Roll", "Azimuth", "Rudder",
        "Elevator", "Temperature", "Pressure", "Humidity"
    )

    private val sensorLogData = mutableListOf<List<String>>()

    fun startLogging() {
        if (!isLogging) {
            isLogging = true
            sensorLogData.clear() // 開始時にクリア
            val startTime = LocalDateTime.now()
            fileName = "flight_log_${startTime.format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))}.xlsx"
            localFile = File(context.getExternalFilesDir(null), fileName) // localFile の生成もここで行う

            // Timer を使用して定期的にログ記録
            timer = Timer()
            timer?.schedule(0, 1000) {
                sensorValueProvider?.getSensorValue()?.let { sensorData ->
                    handler.post {
                        sensorLogData.add(sensorData)
                    }
                }
            }
            Log.d("SensorUploader", "Logging started using template.")
        }
    }

    fun stopLogging() {
        isLogging = false
        timer?.cancel()
        timer = null
        Log.d("SensorUploader", "Logging stopped, preparing for upload with template.")
    }

    private fun writeToExcel(data: List<String>) {
        sheet?.let { sh ->
            val row = sh.createRow(rowNum++)
            data.forEachIndexed { index, value ->
                val cell = row.createCell(index)
                when (index) {
                    1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16 -> { // 数値として書き込みたい列のインデックス
                        try {
                            val numericValue = value.toDouble()
                            cell?.setCellValue(numericValue)
                        } catch (e: NumberFormatException) {
                            cell?.setCellValue(value) // パース失敗時は文字列として書き込む
                            Log.w("ExcelWrite", "Could not parse as double: $value at index $index")
                        }
                    }
                    else -> {
                        cell?.setCellValue(value) // Timestamp は文字列として書き込む
                    }
                }
            }
        }
    }

    fun closeAndUploadToDrive() {
        localFile?.let { file ->
            try {
                val inputStream = context.assets.open(templateFileName)
                workbook = XSSFWorkbook(inputStream)
                sheet = workbook?.getSheet("SensorData")
                rowNum = 0 // シートを開いた後にリセット

                // ヘッダー行を再書き込み
                val headerRow = sheet?.getRow(rowNum++) ?: sheet?.createRow(0)
                sensorHeaders.forEachIndexed { index, header ->
                    headerRow?.createCell(index)?.setCellValue(header)
                }

                // 新しいデータを書き込む
                sensorLogData.forEach { data ->
                    writeToExcel(data)
                }

                val outputStream = FileOutputStream(localFile)
                workbook?.write(outputStream)
                workbook?.close()
                outputStream.close()
                Log.d("SensorUploader", "Excel file saved locally: ${file.absolutePath}")

                val driveService = createDriveService(context)
                uploadFileToDriveInternal(
                    driveService,
                    file,
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                )

            } catch (e: IOException) {
                Log.e("SensorUploader", "Error handling Excel template: ${e.message}", e)
            } finally {
                workbook = null
                sheet = null
            }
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

