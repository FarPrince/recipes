package com.flauschcode.broccoli.backup.v2

import com.fasterxml.jackson.databind.ObjectMapper
import com.flauschcode.broccoli.category.Category
import com.flauschcode.broccoli.recipe.Recipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupV2Test {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun recipe(title: String, updatedAt: Long = 1000, image: String = "") = Recipe().apply {
        this.title = title
        description = "Desc of $title"
        servings = "4"
        preparationTime = "1h 15m"
        source = "https://example.com/$title"
        ingredients = "# Dough\n500 g flour\n1 egg\n# Topping\n2 tbsp sugar"
        directions = "Mix.\n# Bake\nBake 20 minutes.\nCool."
        nutritionalValues = "Calories: 300"
        notes = "Tasty"
        isFavorite = true
        lastCookedAt = 1234
        this.updatedAt = updatedAt
        imageName = image
        categories = arrayListOf(Category(1, "Baking"), Category(2, "Sweet"))
    }

    private fun assertSameRecipe(expected: Recipe, actual: Recipe) {
        assertEquals(expected.uuid, actual.uuid)
        assertEquals(expected.updatedAt, actual.updatedAt)
        assertEquals(expected.title, actual.title)
        assertEquals(expected.description, actual.description)
        assertEquals(expected.servings, actual.servings)
        assertEquals(expected.preparationTime, actual.preparationTime)
        assertEquals(expected.source, actual.source)
        assertEquals(expected.ingredients, actual.ingredients)
        assertEquals(expected.directions, actual.directions)
        assertEquals(expected.nutritionalValues, actual.nutritionalValues)
        assertEquals(expected.notes, actual.notes)
        assertEquals(expected.isFavorite, actual.isFavorite)
        assertEquals(expected.lastCookedAt, actual.lastCookedAt)
    }

    @Test
    fun missing_text_reads_as_empty() {
        val r = Recipe().apply { nutritionalValues = null; notes = null; title = null }
        assertEquals("", r.nutritionalValues)
        assertEquals("", r.notes)
        assertEquals("", r.title)
    }

    @Test
    fun json_ld_round_trip_is_lossless_and_standard() {
        val r = recipe("Cinnamon Rolls")
        val json = BackupSerializer.toJsonLd(r, "images/abc.jpg")
        val item = BackupSerializer.fromJsonLd(json, "recipes/cinnamon-rolls-1234abcd.json")!!
        assertSameRecipe(r, item.recipe)
        assertTrue(item.hasIdentity)
        assertEquals(listOf("Baking", "Sweet"), item.categoryNames)
        assertEquals("images/abc.jpg", item.imagePath)

        // Standard schema.org fields for other tools.
        assertTrue(json.contains("\"@type\": \"Recipe\""))
        assertTrue(json.contains("\"totalTime\": \"PT1H15M\""))
        assertTrue(json.contains("\"HowToSection\""))
        assertTrue(json.contains("\"500 g flour\""))
        assertFalse(json.contains("\"# Dough\"".replace("\"", "\"recipeIngredient")))
    }

    @Test
    fun foreign_json_ld_is_read_without_identity() {
        val json = """{"@context":"https://schema.org","@type":"Recipe","name":"Soup","recipeIngredient":["1 l water"],
            "recipeInstructions":[{"@type":"HowToSection","name":"Cook","itemListElement":[{"@type":"HowToStep","text":"Boil."}]}],
            "recipeCategory":"Dinner","isBasedOn":"https://soup.example"}"""
        val item = BackupSerializer.fromJsonLd(json)!!
        assertFalse(item.hasIdentity)
        assertEquals("Soup", item.recipe.title)
        assertEquals("# Cook\nBoil.", item.recipe.directions)
        assertEquals("https://soup.example", item.recipe.source)
        assertEquals(listOf("Dinner"), item.categoryNames)
    }

    @Test
    fun folder_backup_is_incremental() {
        val dir = tmp.newFolder("backup")
        val images = tmp.newFolder("images")
        File(images, "img1.jpg").writeBytes(ByteArray(100) { 1 })
        val store = FileStore(dir)
        val writer = BackupWriter(store) { File(images, it) }
        val a = recipe("Apple Pie", image = "img1.jpg")
        val b = recipe("Brownies")

        val first = writer.write(listOf(a, b), listOf("Baking", "Sweet", "Empty"), "1.0", Instant.EPOCH)
        assertEquals(BackupWriter.Result(2, 0, 0), first)
        assertNotNull(store.read(BackupFormat.recipePath("Apple Pie", a.uuid)))
        assertNotNull(store.read(BackupFormat.imagePath(a.uuid)))
        assertTrue("photos are hidden from gallery apps", File(dir, "images/.nomedia").isFile)
        val manifest = BackupFormat.json.decodeFromString(Manifest.serializer(), store.read("manifest.json")!!.decodeToString())
        assertEquals(listOf("Baking", "Empty", "Sweet"), manifest.categories)

        val bFile = File(dir, BackupFormat.recipePath("Brownies", b.uuid))
        val bModified = bFile.lastModified()
        Thread.sleep(20)

        // Nothing changed: nothing written.
        assertEquals(BackupWriter.Result(0, 0, 2), writer.write(listOf(a, b), listOf(), "1.0", Instant.EPOCH))

        // Rename A, delete B.
        val oldAFile = BackupFormat.recipePath("Apple Pie", a.uuid)
        a.title = "Apple Crumble"
        assertEquals(BackupWriter.Result(1, 1, 0), writer.write(listOf(a), listOf(), "1.0", Instant.EPOCH))
        assertNull(store.read(oldAFile))
        assertNotNull(store.read(BackupFormat.recipePath("Apple Crumble", a.uuid)))
        assertFalse(bFile.exists())
        assertTrue(bModified > 0)

        // Read it back.
        val contents = BackupReader(store).read()
        assertEquals(1, contents.items.size)
        assertSameRecipe(a, contents.items[0].recipe)
        assertEquals(BackupFormat.imagePath(a.uuid), contents.items[0].imagePath)
    }

    @Test
    fun shared_folder_never_loses_a_later_cooked_time() {
        val store = FileStore(tmp.newFolder("backup"))
        val writer = BackupWriter(store) { null }
        val onPhone = recipe("Soup").apply { lastCookedAt = 5000 }
        // The same recipe on a tablet that has not cooked it since.
        val onTablet = recipe("Soup").apply { uuid = onPhone.uuid; lastCookedAt = 1000 }

        writer.write(listOf(onPhone), listOf(), "1.0", Instant.EPOCH)
        assertEquals(BackupWriter.Result(0, 0, 1), writer.write(listOf(onTablet), listOf(), "1.0", Instant.EPOCH))
        assertEquals(5000, BackupReader(store).read().items.single().recipe.lastCookedAt)

        // A real edit on the tablet is written, still with the later cooked time.
        onTablet.notes = "More salt"
        assertEquals(BackupWriter.Result(1, 0, 0), writer.write(listOf(onTablet), listOf(), "1.0", Instant.EPOCH))
        val read = BackupReader(store).read().items.single().recipe
        assertEquals("More salt", read.notes)
        assertEquals(5000, read.lastCookedAt)
    }

    @Test
    fun orphaned_owned_files_are_removed_but_foreign_files_kept() {
        val dir = tmp.newFolder("backup")
        File(dir, "recipes").mkdirs()
        File(dir, "recipes/old-recipe-deadbeef.json").writeText("{}")
        File(dir, "recipes/README.txt").writeText("mine")
        BackupWriter(FileStore(dir)) { null }.write(listOf(recipe("Soup")), listOf(), "1.0", Instant.EPOCH)
        assertFalse(File(dir, "recipes/old-recipe-deadbeef.json").exists())
        assertTrue(File(dir, "recipes/README.txt").exists())
    }

    @Test
    fun zip_export_can_be_read_back() {
        val zip = tmp.newFile("export.zip")
        val r = recipe("Lasagna")
        ZipWriteStore(FileOutputStream(zip)).use { BackupWriter(it) { null }.write(listOf(r), listOf("Baking"), "1.0", Instant.EPOCH, incremental = false) }
        val out = tmp.newFolder("out")
        assertTrue(zip.inputStream().use { Zips.extract(it, out) })
        val root = Zips.backupRoot(out)!!
        val contents = BackupReader(FileStore(root)).read()
        assertSameRecipe(r, contents.items.single().recipe)
        assertTrue(contents.categories.containsAll(listOf("Baking", "Sweet")))
    }

    @Test
    fun zip_slip_entries_are_ignored() {
        val zip = tmp.newFile("evil.zip")
        ZipOutputStream(FileOutputStream(zip)).use { z ->
            z.putNextEntry(ZipEntry("../../evil.txt")); z.write(1); z.closeEntry()
            z.putNextEntry(ZipEntry("ok.txt")); z.write(1); z.closeEntry()
        }
        val out = tmp.newFolder("x", "y")
        zip.inputStream().use { Zips.extract(it, out) }
        assertTrue(File(out, "ok.txt").exists())
        assertFalse(File(out.parentFile.parentFile, "evil.txt").exists())
    }

    @Test
    fun legacy_archive_is_read() {
        val dir = tmp.newFolder("legacy")
        val mapper = ObjectMapper()
        // A .broccoli-archive: categories.json + nested .broccoli zips (recipe JSON + JPEG).
        File(dir, "categories.json").writeText(mapper.writeValueAsString(listOf(Category("Baking"), Category("Unused"))))
        val legacyRecipe = recipe("Old Cake")
        for (i in 0..1) {
            ZipOutputStream(FileOutputStream(File(dir, "Old_Cake$i.broccoli"))).use { z ->
                z.putNextEntry(ZipEntry("Old Cake.json"))
                val node = mapper.valueToTree<com.fasterxml.jackson.databind.node.ObjectNode>(legacyRecipe)
                node.remove("uuid"); node.remove("updatedAt")
                z.write(mapper.writeValueAsBytes(node))
                z.closeEntry()
                z.putNextEntry(ZipEntry("JPEG_1.jpg")); z.write(ByteArray(10)); z.closeEntry()
            }
        }
        val reader = LegacyReader(dir)
        assertTrue(reader.canRead())
        val contents = reader.read()
        assertTrue(contents.legacy)
        assertEquals(2, contents.items.size)
        assertEquals("Old Cake", contents.items[0].recipe.title)
        assertEquals(legacyRecipe.ingredients, contents.items[0].recipe.ingredients)
        assertFalse(contents.items[0].hasIdentity)
        assertNotNull(FileStore(dir).read(contents.items[0].imagePath!!))
        assertTrue(contents.categories.containsAll(listOf("Baking", "Unused", "Sweet")))

        // Restoring the same legacy recipe twice inserts it once.
        val actions = RestoreMerger.plan(emptyList(), contents.items)
        assertEquals(MergeSummary(1, 0, 1), RestoreMerger.summarize(actions))
    }

    @Test
    fun merge_rules() {
        val existing = recipe("A", updatedAt = 100)
        val ex = listOf(ExistingRecipe(7, existing.uuid, 100, "A", existing.source))

        fun item(r: Recipe, identity: Boolean = true) = BackupItem(r, emptyList(), null, identity)
        val newer = recipe("A2", updatedAt = 200).apply { uuid = existing.uuid }
        val older = recipe("A0", updatedAt = 50).apply { uuid = existing.uuid }
        val same = recipe("A", updatedAt = 100).apply { uuid = existing.uuid }
        val fresh = recipe("B")
        val foreignDuplicate = recipe("a").apply { source = existing.source }
        val foreignNew = recipe("C")

        val actions = RestoreMerger.plan(ex, listOf(item(newer), item(fresh), item(foreignDuplicate, false), item(foreignNew, false)))
        assertTrue(actions[0] is MergeAction.Update && (actions[0] as MergeAction.Update).existing.id == 7L)
        assertTrue(actions[1] is MergeAction.Insert)
        assertTrue(actions[2] is MergeAction.Skip)
        assertTrue(actions[3] is MergeAction.Insert)

        assertTrue(RestoreMerger.plan(ex, listOf(item(older))).single() is MergeAction.Skip)
        assertTrue(RestoreMerger.plan(ex, listOf(item(same))).single() is MergeAction.Skip)

        // Duplicate uuid inside one backup: the newer copy wins.
        val dupOld = recipe("D", updatedAt = 1).apply { uuid = fresh.uuid }
        val dup = RestoreMerger.plan(emptyList(), listOf(item(dupOld), item(fresh)))
        assertTrue(dup[0] is MergeAction.Skip)
        assertTrue(dup[1] is MergeAction.Insert)
    }

    @Test
    fun slugs_and_durations() {
        assertEquals("saftiger-veganer-zitronenkuchen", BackupFormat.slug("Saftiger veganer Zitronenkuchen!"))
        assertEquals("creme-brulee", BackupFormat.slug("Crème brûlée"))
        assertEquals("recipe", BackupFormat.slug("寿司"))
        assertEquals("PT45M", BackupSerializer.isoDuration("45m"))
        assertEquals("PT2H", BackupSerializer.isoDuration("2h"))
        assertEquals("PT1H15M", BackupSerializer.isoDuration("1:15"))
        assertEquals("PT45M", BackupSerializer.isoDuration("0:45"))
        assertEquals("PT2H", BackupSerializer.isoDuration("2:00"))
        assertNull(BackupSerializer.isoDuration("overnight"))
        assertNull(BackupSerializer.isoDuration("1h 15"))
        assertNull(BackupSerializer.isoDuration("30-40 min"))
        assertNull(BackupSerializer.isoDuration("overnight + 30 min"))
        assertEquals("PT52H45M", BackupSerializer.isoDuration("2d 4h 45m"))
    }
}
