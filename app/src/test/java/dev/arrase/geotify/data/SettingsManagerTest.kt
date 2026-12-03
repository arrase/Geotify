package dev.arrase.geotify.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.File
import java.io.IOException

class SettingsManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun TestScope.createDataStore(): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempFolder.newFolder(), "settings.preferences_pb") }
        )

    @Test
    fun defaultValues_matchSettingsDefaults() = runTest {
        val manager = SettingsManager(createDataStore())

        assertEquals(SettingsDefaults.APP_THEME, manager.appTheme.first())
        assertEquals(SettingsDefaults.MAP_THEME, manager.mapTheme.first())
        assertEquals(SettingsDefaults.OUTER_RADIUS_N, manager.outerRadiusN.first())
        assertEquals(SettingsDefaults.INNER_RADIUS_R, manager.innerRadiusR.first())
        assertEquals(
            SettingsDefaults.LOCATION_CACHE_TIMEOUT_SECS,
            manager.locationCacheTimeoutSecs.first()
        )
        assertEquals(
            SettingsDefaults.RECALCULATION_DEBOUNCE_SECS,
            manager.recalculationDebounceSecs.first()
        )
        assertEquals(
            SettingsDefaults.MASTER_GEOFENCE_RESPONSIVENESS_SECS,
            manager.masterGeofenceResponsivenessSecs.first()
        )
        assertEquals(
            SettingsDefaults.POI_GEOFENCE_RESPONSIVENESS_SECS,
            manager.poiGeofenceResponsivenessSecs.first()
        )
        assertNull(manager.lastRecalcLocation.first())
    }

    @Test
    fun writeAndReadPreferences_persistUpdatedValues() = runTest {
        val manager = SettingsManager(createDataStore())

        manager.setAppTheme(ThemeSetting.DARK)
        manager.setMapTheme(ThemeSetting.LIGHT)
        manager.setOuterRadiusN(25f)
        manager.setInnerRadiusR(10f)
        manager.setLocationCacheTimeoutSecs(90)
        manager.setRecalculationDebounceSecs(15)
        manager.setMasterGeofenceResponsivenessSecs(60)
        manager.setPoiGeofenceResponsivenessSecs(120)

        assertEquals(ThemeSetting.DARK, manager.appTheme.first())
        assertEquals(ThemeSetting.LIGHT, manager.mapTheme.first())
        assertEquals(25f, manager.outerRadiusN.first())
        assertEquals(10f, manager.innerRadiusR.first())
        assertEquals(90, manager.locationCacheTimeoutSecs.first())
        assertEquals(15, manager.recalculationDebounceSecs.first())
        assertEquals(60, manager.masterGeofenceResponsivenessSecs.first())
        assertEquals(120, manager.poiGeofenceResponsivenessSecs.first())
    }

    @Test
    fun lastRecalcLocation_distinguishesZeroCoordinatesFromUnset() = runTest {
        val manager = SettingsManager(createDataStore())

        assertNull(manager.lastRecalcLocation.first())

        manager.setLastRecalcLocation(0.0, 0.0)
        assertEquals(LatLng(0.0, 0.0), manager.lastRecalcLocation.first())

        manager.setLastRecalcLocation(40.4168, -3.7038)
        assertEquals(LatLng(40.4168, -3.7038), manager.lastRecalcLocation.first())
    }

    @Test
    fun invalidThemeNames_fallBackToDefaults() = runTest {
        val dataStore = createDataStore()
        dataStore.edit { preferences ->
            preferences[stringPreferencesKey("app_theme")] = "UNKNOWN_THEME"
            preferences[stringPreferencesKey("map_theme")] = "UNKNOWN_MAP_THEME"
        }
        val manager = SettingsManager(dataStore)

        assertEquals(SettingsDefaults.APP_THEME, manager.appTheme.first())
        assertEquals(SettingsDefaults.MAP_THEME, manager.mapTheme.first())
    }

    @Test
    fun contextConstructor_readsDefaultPreferences() = runTest {
        val context: Context = mock()
        whenever(context.applicationContext).thenReturn(context)
        whenever(context.filesDir).thenReturn(tempFolder.newFolder())

        val manager = SettingsManager(context)

        assertEquals(SettingsDefaults.OUTER_RADIUS_N, manager.outerRadiusN.first())
    }

    @Test
    fun ioException_recoversWithDefaults() = runTest {
        val manager = SettingsManager(FailingDataStore(IOException("Corrupt DataStore")))

        assertEquals(listOf(SettingsDefaults.OUTER_RADIUS_N), manager.outerRadiusN.toList())
        assertEquals(listOf<LatLng?>(null), manager.lastRecalcLocation.toList())
    }

    @Test
    fun nonIoException_propagates() = runTest {
        val manager = SettingsManager(FailingDataStore(IllegalStateException("Unexpected")))

        try {
            manager.outerRadiusN.first()
            fail("Expected IllegalStateException")
        } catch (e: IllegalStateException) {
            assertEquals("Unexpected", e.message)
        }

        try {
            manager.lastRecalcLocation.first()
            fail("Expected IllegalStateException")
        } catch (e: IllegalStateException) {
            assertEquals("Unexpected", e.message)
        }
    }

    private class FailingDataStore(private val error: Throwable) : DataStore<Preferences> {
        override val data: Flow<Preferences> = flow { throw error }
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            throw error
    }
}
