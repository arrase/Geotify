package dev.arrase.geotify.data.dao

import dev.arrase.geotify.data.entity.LocationReminderCount
import dev.arrase.geotify.data.entity.ReminderEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderDaoTest {

    @Test
    fun updateInRangeStatus_withEmptyList_clearsWithoutSetting() = runTest {
        val dao = RecordingReminderDao()

        dao.updateInRangeStatus(emptyList())

        assertEquals(1, dao.clearCalls)
        assertTrue(dao.inRangeBatches.isEmpty())
    }

    @Test
    fun updateInRangeStatus_withLocationIds_clearsThenSetsInRange() = runTest {
        val dao = RecordingReminderDao()

        dao.updateInRangeStatus(listOf("loc-1", "loc-2"))

        assertEquals(1, dao.clearCalls)
        assertEquals(listOf(listOf("loc-1", "loc-2")), dao.inRangeBatches)
    }

    private class RecordingReminderDao : ReminderDao {
        var clearCalls = 0
        val inRangeBatches = mutableListOf<List<String>>()

        override fun observeActiveReminderCounts(): Flow<List<LocationReminderCount>> = emptyFlow()
        override fun observeAll(): Flow<List<ReminderEntity>> = emptyFlow()
        override suspend fun getActiveReminders(): List<ReminderEntity> = emptyList()
        override suspend fun getActiveByLocationId(locationId: String): List<ReminderEntity> = emptyList()
        override suspend fun insert(reminder: ReminderEntity) = Unit
        override suspend fun update(reminder: ReminderEntity) = Unit
        override suspend fun deactivate(id: String) = Unit
        override suspend fun deleteById(id: String): Int = 0

        override suspend fun clearAllInRange() {
            clearCalls++
        }

        override suspend fun setInRangeForLocationIds(locationIds: List<String>) {
            inRangeBatches.add(locationIds)
        }
    }
}
