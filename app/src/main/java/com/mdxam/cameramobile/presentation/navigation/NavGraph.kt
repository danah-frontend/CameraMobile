package com.mdxam.cameramobile.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mdxam.cameramobile.presentation.screens.camera.CameraScreen
import com.mdxam.cameramobile.presentation.screens.gallery.GalleryScreen
import kotlinx.serialization.Serializable
import java.io.Serial

@Composable
fun NavGraph() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Screen.Camera
    ) {
        composable<Screen.Camera> {
            CameraScreen(
                onOpenGallery = {
                    navController.navigate(Screen.Gallery)
                }
            )
        }

        composable<Screen.Gallery> {
            GalleryScreen(
                onBackClick = {
                    navController.popBackStack()
                },
                onMediaClick = {}
            )
        }
    }
}


@Serializable
sealed interface Screen{
    @Serializable
    data object Camera: Screen

    @Serializable
    data object Gallery : Screen
}