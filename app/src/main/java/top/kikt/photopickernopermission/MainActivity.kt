package top.kikt.photopickernopermission

import android.Manifest
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.provider.MediaStore.MATCH_INCLUDE
import android.provider.MediaStore.QUERY_ARG_MATCH_FAVORITE
import android.provider.OpenableColumns
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.rememberAsyncImagePainter
import top.kikt.photopickernopermission.ui.theme.PhotoPickerNoPermissionTheme
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PhotoPickerNoPermissionTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    ImagePickerScreen(
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@Composable
fun ImagePickerScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var uriInfoText by remember { mutableStateOf("") }
    var showDialog by remember { mutableStateOf(false) }
    var fileName by remember { mutableStateOf("") }

    // Permission launcher for older Android versions
    val requestPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.entries.all { it.value }
        if (allGranted) {
            selectedImageUri?.let { exportImageFile(context, it, fileName) }
        } else {
            Toast.makeText(context, "需要存储权限才能导出文件", Toast.LENGTH_SHORT).show()
        }
    }

    // Create a launcher for the image picker
    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        // Check if the result is OK and data is not null
        if (result.resultCode == ComponentActivity.RESULT_OK) {
            selectedImageUri = result.data?.data

            // 获取URI对应的所有列信息
            selectedImageUri?.let { uri ->
                // 获取文件名
                fileName = getFileName(context, uri)

                val contentResolver = context.contentResolver
                val cursor = contentResolver.query(uri, null, null, null, null)

                val infoBuilder = StringBuilder()
                infoBuilder.append("URI: $uri\n\n")

                cursor?.use { c ->
                    val columnCount = c.columnCount
                    infoBuilder.append("Total columns: $columnCount\n\n")

                    // 获取所有列名
                    val columnNames = c.columnNames

                    // 移动到第一行
                    if (c.moveToFirst()) {
                        // 遍历所有列
                        for (i in 0 until columnCount) {
                            val columnName = columnNames[i]
                            val columnValue = try {
                                when (c.getType(i)) {
                                    android.database.Cursor.FIELD_TYPE_NULL -> "null"
                                    android.database.Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                                        .toString()

                                    android.database.Cursor.FIELD_TYPE_FLOAT -> c.getFloat(i)
                                        .toString()

                                    android.database.Cursor.FIELD_TYPE_STRING -> c.getString(i)
                                    android.database.Cursor.FIELD_TYPE_BLOB -> "[BLOB]"
                                    else -> "Unknown type"
                                }
                            } catch (e: Exception) {
                                "Error: ${e.message}"
                            }

                            infoBuilder.append("$columnName: $columnValue\n")
                        }
                    }
                }

                uriInfoText = infoBuilder.toString()
                Log.d("ImagePicker", uriInfoText)

                // 显示弹窗
                showDialog = true
            }
        }
    }

    val queryMediaStorePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        Log.w("AAAABBB", "queryMediaStorePermissionLauncher: $result")
        val allGranted = result.entries.all { it.value }
        if (allGranted) {
            val cr = context.contentResolver

            val queryArgs = Bundle()
            queryArgs.putInt(
                QUERY_ARG_MATCH_FAVORITE,
                3,
            ); // 或者 MediaStore.Files.FileColumns.MATCH_NOT_FAVORITE

            val uri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL);

            cr.query(uri, null, queryArgs, null)?.use { cursor ->

                if (cursor.count == 0) {
                    Log.w("AAAABBB", "No files found")
                }

                while (cursor.moveToNext()) {
                    fun showValue(columnName: String) {
                        val columnIndex = cursor.getColumnIndex(columnName)
                        if (columnIndex == -1) {
                            Log.w("AAAABBB", "Column not found")
                            return
                        }
                        val value = cursor.getString(columnIndex)
                        Log.w("AAAABBB", "Column: $columnName, Value: $value")
                    }

                    showValue(MediaStore.Files.FileColumns._ID)
                    showValue(MediaStore.Files.FileColumns.DATA)
                    showValue(MediaStore.Files.FileColumns.DATE_MODIFIED)
                    showValue(MediaStore.Files.FileColumns.DATE_ADDED)
                    showValue(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    showValue(MediaStore.Files.FileColumns.MIME_TYPE)
                }
            }
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Display selected image if available
        selectedImageUri?.let { uri ->
            Image(
                painter = rememberAsyncImagePainter(uri),
                contentDescription = "Selected Image",
                modifier = Modifier.size(300.dp),
                contentScale = ContentScale.Fit
            )
            Spacer(modifier = Modifier.height(16.dp))

            // 显示文件名
            if (fileName.isNotEmpty()) {
                Text(
                    text = "文件名: $fileName",
                    fontSize = 16.sp,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }

            // 添加导出按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Button(
                    onClick = {
                        // 检查权限并导出文件
                        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                            // Android 9 (API 28) 及以下需要请求权限
                            val hasStoragePermission = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.WRITE_EXTERNAL_STORAGE
                            ) == PackageManager.PERMISSION_GRANTED

                            if (hasStoragePermission) {
                                exportImageFile(context, uri, fileName)
                            } else {
                                // 请求权限
                                requestPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_EXTERNAL_STORAGE,
                                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                                    )
                                )
                            }
                        } else {
                            // Android 10 (API 29) 及以上不需要存储权限
                            exportImageFile(context, uri, fileName)
                        }
                    }
                ) {
                    Text(text = "导出源文件")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        // Button to pick an image
        Button(
            onClick = {
                // Create an intent to pick an image
                val intent =
                    Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
                pickImageLauncher.launch(intent)
            }
        ) {
            Text(text = "选择图片")
        }

        Button(onClick = {
            // 打开收藏夹
//            直接从MediaStore中打开收藏夹
            queryMediaStorePermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_MEDIA_IMAGES,
                )
            )
        }) {
            Text(text = "显示收藏图片")
        }
    }

    // 显示URI信息的弹窗
    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = {
                Text(
                    text = "URI 信息",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        text = uriInfoText,
                        fontSize = 14.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("关闭")
                }
            }
        )
    }
}

// 获取文件名
private fun getFileName(context: Context, uri: Uri): String {
    var result: String = ""
    if (uri.scheme == "content") {
        val cursor = context.contentResolver.query(uri, null, null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                val nameIndex = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1) {
                    result = it.getString(nameIndex)
                }
            }
        }
    }
    if (result.isEmpty()) {
        result = uri.path?.let { File(it).name } ?: "unknown_file"
    }
    return result
}

// 导出图片文件
private fun exportImageFile(context: Context, uri: Uri, fileName: String) {
    try {
        // 创建目标文件
        val downloadsDir =
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val destFileName = if (fileName.contains(".")) {
            val name = fileName.substringBeforeLast(".")
            val ext = fileName.substringAfterLast(".")
            "${name}_$timestamp.$ext"
        } else {
            "${fileName}_$timestamp"
        }

        val destFile = File(downloadsDir, destFileName)

        // 复制文件内容
        context.contentResolver.openInputStream(uri)?.use { inputStream ->
            FileOutputStream(destFile).use { outputStream ->
                val buffer = ByteArray(4 * 1024) // 4K buffer
                var read: Int
                while (inputStream.read(buffer).also { read = it } != -1) {
                    outputStream.write(buffer, 0, read)
                }
                outputStream.flush()
            }
        }

        // 通知媒体扫描器扫描新文件
        val mediaScanIntent = Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE)
        val contentUri = Uri.fromFile(destFile)
        mediaScanIntent.data = contentUri
        context.sendBroadcast(mediaScanIntent)

        // 显示成功消息
        Toast.makeText(context, "文件已保存到下载目录: $destFileName", Toast.LENGTH_LONG).show()

    } catch (e: IOException) {
        Log.e("ImagePicker", "Error exporting file", e)
        Toast.makeText(context, "导出文件失败: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}

@Preview(showBackground = true)
@Composable
fun ImagePickerScreenPreview() {
    PhotoPickerNoPermissionTheme {
        ImagePickerScreen()
    }
}