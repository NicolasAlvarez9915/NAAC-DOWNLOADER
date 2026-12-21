package com.naac.downloader.domain.repository

import com.naac.downloader.domain.model.AppearanceMode
import kotlinx.coroutines.flow.Flow

interface AppearancePreferencesRepository {
    val appearanceMode: Flow<AppearanceMode>

    suspend fun setAppearanceMode(mode: AppearanceMode)
}
