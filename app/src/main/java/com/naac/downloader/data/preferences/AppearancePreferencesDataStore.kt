package com.naac.downloader.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.naac.downloader.domain.repository.AppearancePreferencesRepository

private val Context.appearancePreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "appearance_preferences",
)

fun createAppearancePreferencesRepository(
    context: Context,
): AppearancePreferencesRepository =
    DataStoreAppearancePreferencesRepository(
        context.applicationContext.appearancePreferencesDataStore,
    )
