package com.mdxam.cameramobile.di

import android.content.Context
import com.mdxam.cameramobile.data.local.MediaStoreManager
import com.mdxam.cameramobile.presentation.screens.camera.CameraSession
import dagger.Module
import dagger.Provides
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal object CameraModule {
    // У каждого экрана своя сессия, поэтому здесь нет @Singleton.
    @Provides
    fun provideCameraSession(
        @ApplicationContext context: Context,
        mediaStoreManager: MediaStoreManager
    ): CameraSession = CameraSession(context, mediaStoreManager::deleteBrokenVideo)
}

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface CameraSessionEntryPoint {
    fun cameraSession(): CameraSession
}
