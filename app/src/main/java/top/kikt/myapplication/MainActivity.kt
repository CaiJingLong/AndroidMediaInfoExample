package top.kikt.myapplication

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import top.kikt.myapplication.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    ImagePickerScreen(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun ImagePickerScreen(modifier: Modifier = Modifier) {
    var selectedImageUri: Uri? by remember { mutableStateOf(null) }
    var uriInfoText by remember { mutableStateOf("") }
    var showDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current

    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            selectedImageUri = result.data?.data
            selectedImageUri?.let { uri ->
                val cursor = context.contentResolver.query(uri, null, null, null, null)
                val sb = StringBuilder()
                sb.append("URI: $uri\n\n")

                cursor?.use {
                    val columnCount = it.columnCount
                    sb.append("Total columns: $columnCount\n\n")
                    val columnNames = it.columnNames

                    if (it.moveToFirst()) {
                        for (i in 0 until columnCount) {
                            val columnName = columnNames[i]
                            val value = try {
                                when (it.getType(i)) {
                                    android.database.Cursor.FIELD_TYPE_NULL -> "null"
                                    android.database.Cursor.FIELD_TYPE_INTEGER -> it.getLong(i)
                                        .toString()

                                    android.database.Cursor.FIELD_TYPE_FLOAT -> it.getFloat(i)
                                        .toString()

                                    android.database.Cursor.FIELD_TYPE_STRING -> it.getString(i)
                                    android.database.Cursor.FIELD_TYPE_BLOB -> "[BLOB]"
                                    else -> "Unknown type"
                                }
                            } catch (e: Exception) {
                                "Error: ${e.message}"
                            }
                            sb.append("$columnName: $value\n")
                        }
                    }
                }

                uriInfoText = sb.toString()
                Log.d("ImagePicker", uriInfoText)
                showDialog = true
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        // UI Content - Button to pick image
        Button(
            onClick = {
                val intent =
                    Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
                pickImageLauncher.launch(intent)
            },
        ) {
            Text("选择图片")
        }
    }

    // Dialog to show URI info
    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = {
                Text("URI 信息", fontWeight = FontWeight.Bold)
            },
            text = {
                Text(uriInfoText)
            },
            confirmButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("关闭")
                }
            }
        )
    }
}
