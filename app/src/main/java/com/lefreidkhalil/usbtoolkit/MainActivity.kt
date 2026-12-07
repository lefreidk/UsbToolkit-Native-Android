package com.lefreidkhalil.usbtoolkit

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.lefreidkhalil.usbtoolkit.ui.UsbToolkitApp
import com.lefreidkhalil.usbtoolkit.ui.UsbToolkitViewModel
import com.lefreidkhalil.usbtoolkit.ui.theme.UsbToolkitTheme

class MainActivity : ComponentActivity() {

    private val viewModel: UsbToolkitViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.parseColor("#0B0F12")),
            navigationBarStyle = SystemBarStyle.dark(Color.parseColor("#10161C"))
        )
        super.onCreate(savedInstanceState)

        setContent {
            UsbToolkitTheme {
                UsbToolkitApp(viewModel = viewModel)
            }
        }
    }
}
