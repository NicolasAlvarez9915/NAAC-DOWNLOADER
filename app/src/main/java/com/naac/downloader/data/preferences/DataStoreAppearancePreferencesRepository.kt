package com.naac.downloader.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.naac.downloader.domain.model.AppearanceMode
import com.naac.downloader.domain.repository.AppearancePreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val APPEARANCE_MODE_KEY = stringPreferencesKey("appearance_mode")

class DataStoreAppearancePreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) : AppearancePreferencesRepository {
    override val appearanceMode: Flow<AppearanceMode> = dataStore.data.map { preferences ->
        when (preferences[APPEARANCE_MODE_KEY]) {
            AppearanceMode.LIGHT.name -> AppearanceMode.LIGHT
            AppearanceMode.DARK.name -> AppearanceMode.DARK
            AppearanceMode.SYSTEM.name -> AppearanceMode.SYSTEM
            else -> AppearanceMode.SYSTEM
        }
    }

    override suspend fun setAppearanceMode(mode: AppearanceMode) {
        dataStore.edit { preferences ->
            preferences[APPEARANCE_MODE_KEY] = mode.name
        }
    }
}
