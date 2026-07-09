package com.example.poolcontroller

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.poolcontroller.theme.PoolControllerTheme
import java.io.File

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    val crashFile = File(filesDir, "crash_log.txt")
    val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
      try {
        crashFile.writeText(
          "Time: ${java.util.Date()}\n" +
          "Thread: ${thread.name}\n" +
          "Exception: ${throwable.javaClass.name}\n" +
          "Message: ${throwable.message}\n" +
          "Stacktrace:\n${throwable.stackTraceToString()}"
        )
      } catch (e: Exception) {
        Log.e("MainActivity", "Failed to write crash log", e)
      }
      defaultHandler?.uncaughtException(thread, throwable)
    }

    super.onCreate(savedInstanceState)

    enableEdgeToEdge()
    setContent {
      var crashLog by remember { mutableStateOf<String?>(null) }
      LaunchedEffect(Unit) {
        if (crashFile.exists()) {
          try {
            crashLog = crashFile.readText()
          } catch (e: Exception) {
            Log.e("MainActivity", "Failed to read crash log", e)
          }
        }
      }

      PoolControllerTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
          Box(modifier = Modifier.fillMaxSize()) {
            MainNavigation()

            crashLog?.let { log ->
              AlertDialog(
                onDismissRequest = { /* Don't dismiss by clicking outside */ },
                title = { Text("App Crashed on Last Run") },
                text = {
                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .heightIn(max = 300.dp)
                      .verticalScroll(rememberScrollState())
                  ) {
                    Text(
                      text = log,
                      fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                      fontSize = 11.sp
                    )
                  }
                },
                confirmButton = {
                  Button(
                    onClick = {
                      try {
                        crashFile.delete()
                      } catch (e: Exception) {
                        Log.e("MainActivity", "Failed to delete crash file", e)
                      }
                      crashLog = null
                    }
                  ) {
                    Text("Clear & Close")
                  }
                }
              )
            }
          }
        }
      }
    }
  }
}

