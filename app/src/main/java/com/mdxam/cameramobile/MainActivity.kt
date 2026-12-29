package com.mdxam.cameramobile

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.mdxam.cameramobile.presentation.navigation.NavGraph
import com.mdxam.cameramobile.presentation.screens.camera.CameraScreen
import com.mdxam.cameramobile.presentation.ui.theme.CameraMobileTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Тёмная тема камеры используется и при светлой системной теме.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            CameraMobileTheme {
                CameraMobileTheme {
                    NavGraph()
                }
            }
        }
    }
}
