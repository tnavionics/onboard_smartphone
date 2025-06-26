package com.example.BT2025

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
// import org.apache.poi.ss.usermodel.Workbook // Excelワークブック用 - 無効化
// import org.apache.poi.xssf.usermodel.XSSFWorkbook // Excelワークブック用 - 無効化
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
// import com.google.api.client.http.FileContent // Google Drive用 - 無効化
// import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport // Google Drive用 - 無効化
// import com.google.api.client.json.gson.GsonFactory // Google Drive用 - 無効化
// import com.google.api.services.drive.Drive // Google Drive用 - 無効化
// import com.google.api.services.drive.model.FileList // Google Drive用 - 無効化
// import com.google.api.services.drive.model.File as DriveFile // Google Drive用 - 無効化
// import com.google.auth.oauth2.ServiceAccountCredentials // Google Drive用 - 無効化
// import com.google.auth.http.HttpCredentialsAdapter // Google Drive用 - 無効化
import java.util.Timer
import kotlin.concurrent.schedule
import android.os.Environment
import java.io.BufferedWriter
import java.io.FileWriter
// import java.io.FileInputStream // テンプレート読み込み用 - 無効化

class SensorDataUploader(private val context: Context) {

    private val handler = Handler(Looper.getMainLooper())
    private var isLogging = false
    private var fileName: String = ""
    private var localFile: File? = null // これはローカルのCSVファイルになります
    private var bufferedWriter: BufferedWriter? = null // CSV書き込み用
    private var timer: Timer? = null

    // private val templateFileName = "template_log.xlsx" // Google Driveアップロード用Excelテンプレート - 無効化

    private val sensorHeaders = listOf(
        "Timestamp", "Elapsedtime", "Distance", "Latitude", "Longitude", "Altitude",
        "Speed", "Power", "Cadence", "Pitch", "Roll", "Azimuth", "Rudder",
        "Elevator", "Temperature", "Pressure", "Humidity"
    )

    // Excelアップロード用に全てのセンサーデータをメモリに保持するリスト - 無効化
    private val sensorLogDataInMemory = mutableListOf<List<String>>() // ローカルCSVと同期するために残すが、Excel用途では使わない

    fun startLogging() {
        if (!isLogging) {
            isLogging = true
            sensorLogDataInMemory.clear() // ロギング開始時にメモリ上のデータをクリア (ローカルCSVがメイン)

            val startTime = LocalDateTime.now()
            fileName = "flight_log_${startTime.format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))}.csv" // ローカルファイルはCSV
            localFile = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), fileName)
            Log.d("SensorUploader", "Local CSV file path: ${localFile?.absolutePath}")

            try {
                // Documentsディレクトリが存在することを確認
                localFile?.parentFile?.mkdirs()

                // CSVファイルを書き込むためにBufferedWriterを初期化
                bufferedWriter = BufferedWriter(FileWriter(localFile, false))

                // ヘッダー行をCSVに書き込む
                bufferedWriter?.write(sensorHeaders.joinToString(","))
                bufferedWriter?.newLine()
                bufferedWriter?.flush() // ヘッダーをすぐにフラッシュ

                Log.d("SensorUploader", "CSV file created/opened at: ${localFile?.absolutePath}")

                // Timerを使用して定期的にログ記録
                timer = Timer()
                timer?.schedule(0, 1000) { // 1秒ごとに実行するようにスケジュール
                    sensorValueProvider?.getSensorValue()?.let { sensorData ->
                        // データをメモリ上のリストに追加 (Excelアップロード機能が無効化されても、データの参照が必要な場合に備えて残す)
                        handler.post {
                            sensorLogDataInMemory.add(sensorData)
                        }

                        // データをローカルCSVにも書き込む
                        writeToCsv(sensorData)
                        try {
                            bufferedWriter?.flush() // データがディスクに書き込まれるようにする
                        } catch (e: IOException) {
                            Log.e("SensorUploader", "Error flushing CSV file: ${e.message}", e)
                        }
                    }
                }
                Log.d("SensorUploader", "Logging started, writing to CSV every second.") // ログメッセージを更新
            } catch (e: IOException) {
                Log.e("SensorUploader", "Error initializing CSV file for logging: ${e.message}", e)
                isLogging = false // 初期化に失敗した場合はログ記録を停止
            }
        }
    }

    fun stopLogging() {
        if (isLogging) {
            isLogging = false
            timer?.cancel()
            timer = null

            // CSVリソースを閉じる
            try {
                bufferedWriter?.close()
                Log.d("SensorUploader", "CSV file resources closed.")
            } catch (e: IOException) {
                Log.e("SensorUploader", "Error closing CSV file resources: ${e.message}", e)
            } finally {
                bufferedWriter = null
            }
            Log.d("SensorUploader", "Logging stopped.")
        }
    }

    private fun writeToCsv(data: List<String>) {
        val csvLine = data.joinToString(",") { value ->
            "\"${value.replace("\"", "\"\"")}\""
        }
        try {
            bufferedWriter?.write(csvLine)
            bufferedWriter?.newLine()
        } catch (e: IOException) {
            Log.e("CSVWrite", "Could not write line to CSV: ${e.message}", e)
        }
    }

    // Excelにデータを書き込むためのヘルパー関数 - 無効化
    /*
    private fun writeToExcel(sheet: org.apache.poi.ss.usermodel.Sheet, data: List<String>, rowNum: Int): Int {
        val row = sheet.createRow(rowNum)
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
        return rowNum + 1 // 次の行番号を返す
    }
    */

    fun closeAndUploadToDrive() {
        // アップロードを試みる前に、ログ記録が停止され、CSVファイルが閉じられていることを確認します
        stopLogging()

        // Excelアップロード機能全体を無効化
        /*
        CoroutineScope(Dispatchers.IO).launch {
            if (sensorLogDataInMemory.isEmpty()) {
                Log.e("SensorUploader", "No sensor data collected for Excel upload.")
                return@launch
            }

            var tempExcelFile: File? = null
            var workbookForUpload: Workbook? = null
            try {
                // 1. テンプレートファイルを開き、新しいExcelワークブックを作成
                val inputStream = context.assets.open(templateFileName)
                workbookForUpload = XSSFWorkbook(inputStream)
                val sheetForUpload = workbookForUpload.getSheet("SensorData") ?: workbookForUpload.createSheet("SensorData")
                var excelRowNum = 0

                // 2. Excelシートにヘッダーを書き込む (既存のテンプレートに上書き)
                val headerRow = sheetForUpload.getRow(excelRowNum++) ?: sheetForUpload.createRow(0)
                sensorHeaders.forEachIndexed { index, header ->
                    headerRow.createCell(index).setCellValue(header)
                }

                // 3. メモリ内のセンサーデータをExcelシートに書き込む
                sensorLogDataInMemory.forEach { data ->
                    excelRowNum = writeToExcel(sheetForUpload, data, excelRowNum)
                }

                // 4. メモリ内のExcelワークブックを一時ファイルに保存
                tempExcelFile = File(context.cacheDir, "upload_temp_${System.currentTimeMillis()}.xlsx")
                FileOutputStream(tempExcelFile).use { fos ->
                    workbookForUpload.write(fos)
                }
                Log.d("SensorUploader", "Temporary Excel file created for upload: ${tempExcelFile.absolutePath}")

                // 5. この一時的なExcelファイルをGoogleドライブにアップロード
                val driveService = createDriveService(context)
                uploadFileToDriveInternal(
                    driveService,
                    tempExcelFile,
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" // Excel MIMEタイプ
                )

            } catch (e: Exception) {
                Log.e("SensorUploader", "Error creating/uploading Excel file to Drive: ${e.message}", e)
            } finally {
                // 6. クリーンアップ: ワークブックを閉じ、一時Excelファイルを削除
                try {
                    workbookForUpload?.close()
                } catch (e: IOException) {
                    Log.e("SensorUploader", "Error closing temporary Excel workbook: ${e.message}", e)
                }
                tempExcelFile?.delete() // 一時Excelファイルを削除
                Log.d("SensorUploader", "Temporary Excel file deleted.")
            }
        }
        */
        Log.d("SensorUploader", "Excel file creation and Google Drive upload features are disabled.")
    }

    // Google Driveサービスを作成する関数 - 無効化
    /*
    private fun createDriveService(context: Context): Drive {
        val inputStream = context.assets.open("flightlogs-456316-ac488e92ab5f.json")
        val credentials = ServiceAccountCredentials.fromStream(inputStream)
            .createScoped(listOf("https://www.googleapis.com/auth/drive"))

        val transport = GoogleNetHttpTransport.newTrustedTransport()

        return Drive.Builder(
            transport,
            GsonFactory.getDefaultInstance(),
            HttpCredentialsAdapter(credentials) // modern adapter
        ).setApplicationName("Your App Name").build()
    }
    */

    // Google Driveにファイルをアップロードする関数 - 無効化
    /*
    private fun uploadFileToDriveInternal(driveService: Drive, file: File, mimeType: String) {
        try {
            // 1. 'flightlogs' フォルダを検索
            val query = "mimeType='application/vnd.google-apps.folder' and name='flightlogs' and trashed=false"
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
            // アップロードするファイル名は元々のCSVファイル名から拡張子を.xlsxに変更
            fileMetadata.name = file.name.replace(".csv", ".xlsx")
            fileMetadata.parents = listOf(parentId) // 親フォルダのIDを設定

            val mediaContent = FileContent(mimeType, file)
            val uploadedFile = driveService.files().create(fileMetadata, mediaContent)
                .setFields("id, parents") // アップロードされたファイルのIDと親フォルダの情報を取得
                .execute()

            Log.d("DriveUpload", "File uploaded to 'flightlogs'! File ID: ${uploadedFile.id}, Parent IDs: ${uploadedFile.parents}")
        } catch (e: Exception) {
            Log.e("DriveUpload", "Upload to 'flightlogs' failed: ${e.message}", e)
        }
    }
    */

    interface SensorValueProvider {
        fun getSensorValue(): List<String>
    }

    private var sensorValueProvider: SensorValueProvider? = null

    fun setSensorValueProvider(provider: SensorValueProvider) {
        this.sensorValueProvider = provider
    }
}

