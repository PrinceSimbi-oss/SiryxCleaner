package com.simbi.siryxcleaner

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.simbi.siryxcleaner.ui.SiryxApp
import com.simbi.siryxcleaner.ui.SiryxTheme

class MainActivity : ComponentActivity() {
    companion object {
        @Volatile
        var isInForeground: Boolean = false
            private set
    }

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            SiryxTheme {
                SiryxApp(vm)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        isInForeground = true
        vm.onResumed()
    }

    override fun onPause() {
        isInForeground = false
        super.onPause()
    }
}
