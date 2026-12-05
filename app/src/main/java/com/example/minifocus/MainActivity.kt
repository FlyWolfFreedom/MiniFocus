package com.example.minifocus

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.example.minifocus.ui.MiniFocusApp
import com.example.minifocus.ui.MiniFocusTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MiniFocusTheme {
                MiniFocusApp()
            }
        }
    }
}
