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

    @Test
    fun migrate4To5_empties_null_text_and_adds_lastCookedAt() {
        helper.createDatabase(DB, 4).apply {
            execSQL("INSERT INTO recipes (recipeId, title, imageName, description, servings, preparationTime, source, ingredients, directions, nutritionalValues, notes, favorite, uuid, updatedAt) VALUES (1, 'Birria Tacos', '', NULL, '4', '', '', 'beef', 'braise', NULL, NULL, 0, 'u1', 5)")
            close()
        }
        val db = helper.runMigrationsAndValidate(DB, 5, true)
        db.query("SELECT description, nutritionalValues, notes, lastCookedAt, updatedAt FROM recipes").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("", c.getString(0))
            assertEquals("", c.getString(1))
            assertEquals("", c.getString(2))
            assertEquals(0L, c.getLong(3))
            assertEquals(5L, c.getLong(4))
        }
    }

    private companion object {
        const val DB = "migration-test"
    }
}
