package com.naac.downloader.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.naac.downloader.domain.model.AppearanceMode
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppearancePreferencesRepositoryTest {
    private lateinit var dataStoreFile: File
    private lateinit var dataStoreJob: Job
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var repository: DataStoreAppearancePreferencesRepository

    @Before
    fun createDataStore() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        dataStoreFile = File(
            context.cacheDir,
            "appearance-${UUID.randomUUID()}.preferences_pb",
        )
        openDataStore()
    }

    @After
    fun closeDataStore() {
        runBlocking {
            dataStoreJob.cancelAndJoin()
        }
        dataStoreFile.delete()
    }

    @Test
    fun missingAndUnknownValuesUseSystemMode() = runBlocking {
        assertEquals(AppearanceMode.SYSTEM, repository.appearanceMode.first())

        dataStore.edit { preferences ->
            preferences[stringPreferencesKey("appearance_mode")] = "UNRECOGNIZED"
        }

        assertEquals(AppearanceMode.SYSTEM, repository.appearanceMode.first())
    }

    @Test
    fun persistsAndRestoresEverySupportedMode() = runBlocking {
        for (mode in AppearanceMode.entries) {
            repository.setAppearanceMode(mode)
            assertEquals(mode, repository.appearanceMode.first())

            dataStoreJob.cancelAndJoin()
            openDataStore()

            assertEquals(mode, repository.appearanceMode.first())
        }
    }

    private fun openDataStore() {
        dataStoreJob = SupervisorJob()
        dataStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + dataStoreJob),
            produceFile = { dataStoreFile },
        )
        repository = DataStoreAppearancePreferencesRepository(dataStore)
    }
}
