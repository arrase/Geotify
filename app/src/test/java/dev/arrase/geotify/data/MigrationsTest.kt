package dev.arrase.geotify.data

import androidx.sqlite.db.SupportSQLiteDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

class MigrationsTest {

    @Test
    fun all_formsContinuousChainFromV1ToV5() {
        val versions = Migrations.all().map { it.startVersion to it.endVersion }

        assertEquals(listOf(1 to 2, 2 to 3, 3 to 4, 4 to 5), versions)
    }

    @Test
    fun v1ToV2_createsLocationCoordinatesIndex() {
        val sql = runMigration(1, 2)

        assertTrue(sql.contains("CREATE INDEX IF NOT EXISTS index_locations_latitude_longitude"))
        assertTrue(sql.contains("ON locations (latitude, longitude)"))
    }

    @Test
    fun v2ToV3_addsIsInRangeColumn() {
        val sql = runMigration(2, 3)

        assertEquals(
            "ALTER TABLE reminders ADD COLUMN is_in_range INTEGER NOT NULL DEFAULT 0",
            sql
        )
    }

    @Test
    fun v3ToV4_createsActiveRemindersIndex() {
        val sql = runMigration(3, 4)

        assertTrue(sql.contains("CREATE INDEX IF NOT EXISTS index_reminders_is_active_created_at"))
        assertTrue(sql.contains("ON reminders (is_active, created_at)"))
    }

    @Test
    fun v4ToV5_trimsAliasesWithCollisionGuard() {
        val sql = runMigration(4, 5)

        assertTrue(sql.contains("UPDATE locations"))
        assertTrue(sql.contains("TRIM(locations.alias"))
        assertTrue(sql.contains("NOT EXISTS"))
        assertTrue(sql.contains("COLLATE NOCASE"))
    }

    private fun runMigration(startVersion: Int, endVersion: Int): String {
        val db: SupportSQLiteDatabase = mock()
        val migration = Migrations.all().single {
            it.startVersion == startVersion && it.endVersion == endVersion
        }

        migration.migrate(db)

        val sqlCaptor = argumentCaptor<String>()
        verify(db).execSQL(sqlCaptor.capture())
        return sqlCaptor.firstValue
    }
}
