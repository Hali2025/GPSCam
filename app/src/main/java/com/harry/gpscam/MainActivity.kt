package com.harry.gpscam

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.harry.gpscam.ui.CameraScreen
import com.harry.gpscam.ui.theme.GPSCamTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            GPSCamTheme {
                CameraScreen()
            }
        }
    }
}
