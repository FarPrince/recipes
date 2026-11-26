package com.flauschcode.broccoli

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), BroccoliDatabase::class.java)

    @Test
    fun migrate3To4_backfills_uuid_and_updatedAt() {
        helper.createDatabase(DB, 3).apply {
            execSQL("INSERT INTO recipes (recipeId, title, imageName, description, servings, preparationTime, source, ingredients, directions, nutritionalValues, notes, favorite) VALUES (1, 'Soup', '', '', '', '', '', 'water', 'boil', '', '', 0)")
            execSQL("INSERT INTO recipes (recipeId, title, imageName, description, servings, preparationTime, source, ingredients, directions, nutritionalValues, notes, favorite) VALUES (2, 'Bread', '', '', '', '', '', 'flour', 'bake', '', '', 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate(DB, 4, true)
        db.query("SELECT uuid, updatedAt FROM recipes ORDER BY recipeId").use { c ->
            val uuids = mutableSetOf<String>()
            while (c.moveToNext()) {
                val uuid = c.getString(0)
                assertTrue(uuid, uuid.matches(Regex("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}")))
                assertTrue(c.getLong(1) > 0)
                uuids += uuid
            }
            assertEquals(2, uuids.size)
        }
    }

    private companion object {
        const val DB = "migration-test"
    }
}
