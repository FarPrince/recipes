package com.flauschcode.broccoli.recipe.importing.scraper

import com.flauschcode.broccoli.recipe.importing.ImportableRecipeExamples as Ex
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RecipeScraperTest {

    private val labels = linkedMapOf(
        "servingSize" to "Serving", "calories" to "Calories", "fatContent" to "Fat",
        "carbohydrateContent" to "Carbohydrates", "proteinContent" to "Protein",
    )
    private val scraper = RecipeScraper(labels)

    private fun fromJson(json: String, url: String) =
        scraper.scrape(Jsoup.parse("<html><head><script type=\"application/ld+json\">$json</script></head><body></body></html>", url), url)!!

    private fun fixture(name: String, url: String = "https://example.com/recipe/") =
        scraper.scrape(Jsoup.parse(javaClass.getResourceAsStream("/scraper/$name")!!, "UTF-8", url), url)

    @Test
    fun chefkoch() {
        val r = fromJson(Ex.RECIPE_CHEFKOCH, Ex.URL_CHEFKOCH)
        assertEquals("Vegane Chocolate Chip Cookies", r.title)
        assertEquals(Ex.URL_CHEFKOCH, r.source)
        assertEquals("1 Portion(en)", r.servings)
        assertEquals("0:45", r.preparationTime)
        assertEquals("20 g Chiasamen\n50 ml Wasser\n190 g Butterersatz oder Margarine, vegan\n200 g Zucker, braun, alternativ Rohrzucker\n2 TL Zuckerrübensirup, alternativ Melasse, Ahornsirup oder Agavendicksaft\n2 Pck. Vanillezucker\n300 g Weizenmehl oder Dinkelmehl, oder gemischt\n4 g Natron\nn. B. Salz\n200 g Blockschokolade, zartbitter oder Schokotröpfchen", r.ingredientsText)
        assertEquals("Serving: 1\nCalories: 4594 kcal\nFat: 225,86g\nCarbohydrates: 540,65g\nProtein: 77,59g", r.nutritionalValues)
        assertEquals("https://img.chefkoch-cdn.de/rezepte/3212051478029180/bilder/1325560/crop-960x540/vegane-chocolate-chip-cookies.jpg", r.imageUrl)
        assert(r.directionsText.startsWith("Den Backofen auf 180 °C Umluft vorheizen."))
    }

    @Test
    fun yoast() {
        val r = fromJson(Ex.RECIPE_YOAST, Ex.URL_YOAST)
        assertEquals("Vegane Fenchel-Pasta", r.title)
        assertEquals("2", r.servings)
        assertEquals("0:10", r.preparationTime)
        assertEquals("Pasta mit geröstetem Fenchel und Zitrone – ein herrlich leichtes Pastagericht, in nur 10 Minuten fertig zubereitet.", r.description)
        assertEquals(5, r.directions.size)
        assertEquals("", r.nutritionalValues)
        assertEquals("https://stilettosandsprouts.de/wp-content/uploads/2018/05/Vegane_Fenchel_Pasta_02_B.jpg", r.imageUrl)
    }

    @Test
    fun yoast_with_sections_keeps_sections_as_headers() {
        val r = fromJson(Ex.RECIPE_YOAST_WITH_SECTIONS, Ex.URL_YOAST_WITH_SECTIONS)
        assertEquals("▶ Super saftiger veganer Zitronenkuchen ▶ Einfaches, sehr leckeres Rezept ▶ Kommt immer gut an▶ Für 30 cm Kastenbackform.", r.description)
        assertEquals("1", r.servings)
        assertEquals("1:15", r.preparationTime)
        assertEquals(
            listOf(
                "# Vorbereiten", "Kastenbackform mit Backpapier auslegen oder einfetten.", "2 Zitronen abreiben und auspressen.",
                "Backofen vorheizen auf 180 °C (Ober-Unter-Hitze).",
                "# Trockene Zutaten mischen",
            ),
            r.directions.take(5),
        )
        assertEquals(6, r.directions.count { it.startsWith("# ") })
        assertEquals("# Zitronenglasur", r.directions.first { it.startsWith("# Zitronen") })
    }

    @Test
    fun arrified_type_and_images() {
        val a = fromJson(Ex.RECIPE_ARRIFIED_TYPE, Ex.URL_ARRIFIED_TYPE)
        assertEquals("Delicious Egg Salad for Sandwiches", a.title)
        assertEquals("4", a.servings)
        assertEquals("0:35", a.preparationTime)
        assertEquals("Calories: 344 kcal\nFat: 32 g\nSaturated fat: 6 g\nUnsaturated fat: 0 g\nCarbohydrates: 2 g\nSugar: 1 g\nFiber: 0 g\nProtein: 13 g\nCholesterol: 383 mg\nSodium: 351 mg", a.nutritionalValues)

        val b = fromJson(Ex.RECIPE_ARRIFIED_IMAGES, Ex.URL_ARRIFIED_IMAGES)
        assertEquals("Auberginen-Curry mit Reis", b.title)
        assertEquals("https://images.ndr.de/image/5265d7c2-3817-4d1f-b8f0-116ecbb1352d/AAABlL-u-ik/AAABmgWmh8Q/16x9-big/auberginencurry100.jpg?width=1920", b.imageUrl)
    }

    @Test
    fun minimized() {
        val r = fromJson(Ex.MINIMIZED_RECIPE_JSONLD, Ex.URL_CHEFKOCH)
        assertEquals("Vegane Chocolate Chip Cookies", r.title)
        assertEquals(Ex.URL_CHEFKOCH, r.source)
    }

    @Test
    fun no_recipe() {
        assertNull(scraper.scrape(Jsoup.parse("<html><script type=\"application/ld+json\">{\"@type\":\"WebPage\"}</script></html>"), "https://x"))
    }

    @Test
    fun wprm_groups_skip_broken_json_and_resolve_image() {
        val r = fixture("wprm_grouped.html", "https://example.com/rolls/")!!
        assertEquals(
            listOf(
                "# Dough", "500 g flour", "7 g dry yeast", "250 ml milk", "60 g butter",
                "# Filling", "100 g brown sugar", "2 tbsp cinnamon", "60 g butter, softened",
                "# Icing", "120 g powdered sugar", "2 tbsp milk",
            ),
            r.ingredients,
        )
        assertEquals(
            listOf(
                "# Dough", "Mix flour, yeast and warm milk.", "Knead in the butter and let rise for 1 hour.",
                "# Assemble", "Roll out, brush with butter, sprinkle sugar and cinnamon.", "Whisk powdered sugar and milk, drizzle over the rolls.",
            ),
            r.directions,
        )
        assertEquals("Soft & fluffy.", r.description)
        assertEquals("0:55", r.preparationTime)
        assertEquals("https://example.com/wp-content/uploads/rolls.jpg", r.imageUrl)
        assertEquals("12", r.servings)
    }

    @Test
    fun tasty_first_group_without_title() {
        val r = fixture("tasty.html")!!
        assertEquals(
            listOf("8 oz rice noodles", "# Sauce", "3 tbsp tamarind paste", "3 tbsp fish sauce", "2 tbsp palm sugar", "# Stir-fry", "2 eggs", "1 cup bean sprouts", "1/4 cup peanuts, chopped"),
            r.ingredients,
        )
        assertEquals(listOf("Soak the noodles.", "Whisk the sauce.", "Stir-fry everything."), r.directions)
    }

    @Test
    fun mediavine_and_nested_steps() {
        val r = fixture("mediavine.html")!!
        assertEquals("# Meat sauce", r.ingredients.first())
        assertEquals(listOf("# Meat sauce", "# Cheese filling", "# To assemble"), r.ingredients.filter { it.startsWith("#") })
        assertEquals(listOf("Brown the beef", "Mix ricotta and egg.", "Use whole milk ricotta.", "Layer and bake at 375°F for 45 minutes."), r.directions)
    }

    @Test
    fun generic_blog_headings() {
        val r = fixture("generic_blog.html")!!
        assertEquals(
            listOf("# Für den Teig", "300 g Mehl", "200 g Zucker", "1 Tüte Backpulver", "250 ml Sojamilch", "100 g Öl", "# Für die Glasur", "150 g Puderzucker", "2 EL Zitronensaft"),
            r.ingredients,
        )
        // A single list under a generic heading is not a section.
        assertEquals(listOf("Alles verrühren.", "60 Minuten backen.", "Glasur verteilen."), r.directions)
    }

    @Test
    fun microdata_fallback() {
        val r = fixture("microdata.html", "https://example.com/pancakes")!!
        assertEquals("Pancakes", r.title)
        assertEquals(listOf("200 g flour", "2 eggs", "300 ml milk"), r.ingredients)
        assertEquals(listOf("Whisk everything.", "Fry in a hot pan."), r.directions)
        assertEquals("0:20", r.preparationTime)
        assertEquals("4", r.servings)
        assertEquals("https://example.com/img/pancakes.jpg", r.imageUrl)
    }

    @Test
    fun string_ingredients_inline_headers_and_nested_sections() {
        val r = fixture("inline_headers.html")!!
        assertEquals(listOf("# For the paste", "2 chillies", "1 shallot", "# For the curry", "400 ml coconut milk", "2 Ziploc bags: optional"), r.ingredients)
        assertEquals(listOf("# Paste", "Blend.", "Simmer."), r.directions)
    }

    @Test
    fun aligner_rejects_poor_matches() {
        val groups = listOf(HtmlGroup("A", listOf("apples", "pears")), HtmlGroup("B", listOf("bananas")))
        assertNull(SectionAligner.align(listOf("rice", "beans", "corn"), groups))
        assertNotNull(SectionAligner.align(listOf("2 apples", "1 pear", "3 bananas"), listOf(HtmlGroup("A", listOf("2 apples", "1 pear")), HtmlGroup("B", listOf("3 bananas")))))
    }

    @Test
    fun wprm_card_notes_nutrition_label_and_repaired_steps() {
        val r = fixture("wprm_card.html")!!
        assertEquals("2 tbsp corn flour (corn starch)\nsalt (as needed)\n1½ tbsp tomato sauce (ketchup (adjust as needed))\n1 tbsp butter, melted", r.ingredientsText)
        // The card's own text: "⅓" instead of the JSON-LD's "?", and the tip on its own line is no longer glued on.
        assertEquals("Add ⅓ to ½ cup water and cook.\nCook until thick. Tip - use the time to soak the rice.", r.directionsText)
        assertEquals("Storage\n- Keeps for 3 days.\n- Reheat gently.", r.notes)
        assertEquals("Calories: 113 kcal\nSodium: 471 mg\nVitamin A: 360 IU", r.nutritionalValues)
    }

    @Test
    fun headings_fallback_reads_a_table_and_subsections() {
        val r = fixture("cocktail_table.html", "https://example.com/cocktails/pina-colada")!!
        assertEquals("Pina Colada", r.title)
        assertEquals("60 ml Light gold rum\n80 ml Pineapple juice\n15 ml Lime juice", r.ingredientsText)
        assertEquals("# Prepare\nPre-chill a glass.\n# Method\nBLEND all ingredients with ice.\nPOUR into the chilled glass.", r.directionsText)
        assertEquals("https://example.com/img/pina.jpg", r.imageUrl)
    }

    @Test
    fun headings_fallback_reads_paragraphs_and_drops_share_buttons() {
        val r = fixture("plain_blog.html")!!
        assertEquals("1 Aubergine about 320g\n2 Potatoes about 300g\n# For the tempering\n¼ tspn Mustard Seeds", r.ingredientsText)
        assertEquals("Peel and cut the potatoes.\nFry the mustard seeds, then add the vegetables.\nGarnish with coriander.", r.directionsText)
    }

    @Test
    fun microdata_with_partly_tagged_list() {
        val r = fixture("microdata_partial.html")!!
        assertEquals("# For Masala\n1 tbsp Oil\n2 Onions\n2 Tomatoes\n# For Curry\n4-5 tbsp Oil\nTamarind (small lemon size)", r.ingredientsText)
    }

    @Test
    fun dotdash_groups_and_glued_json_ld_line() {
        val r = fixture("dotdash.html")!!
        assertEquals("# For the breadsticks\n1 cup warm water\n2 tablespoons honey\n3 cups flour\n# For the garlic butter\n1/4 cup butter, melted\n1 teaspoon garlic powder", r.ingredientsText)
    }

    @Test
    fun no_headings_no_recipe() {
        assertNull(scraper.scrape(Jsoup.parse("<html><body><h2>Ingredients</h2><p>Just a story.</p></body></html>"), "https://example.com/"))
    }

    @Test
    fun json_ld_shapes_other_importers_handle() {
        val textValue = fromJson("""{"@type":"Recipe","name":"A","recipeIngredient":[{"@type":"PronounceableText","textValue":"1 cup flour"}],
            "recipeInstructions":{"1":{"@type":"HowToStep","text":"Second"},"0":{"@type":"HowToStep","text":"First"}}}""", "https://example.com/")
        assertEquals("1 cup flour", textValue.ingredientsText)
        assertEquals("First\nSecond", textValue.directionsText)

        val listItems = fromJson("""{"@type":"Recipe","name":"B","recipeInstructions":{"@type":"ItemList","itemListElement":[
            {"@type":"ListItem","position":1,"item":"Mix &amp;amp; stir"},{"@type":"HowToStep","text":["Bake","until golden"]}]}}""", "https://example.com/")
        assertEquals("Mix & stir\nBake until golden", listItems.directionsText)

        val jsonString = fromJson("""{"@type":"Recipe","name":"C","recipeInstructions":"[{\"@type\":\"HowToStep\",\"text\":\"Only step\"}]"}""", "https://example.com/")
        assertEquals("Only step", jsonString.directionsText)

        val sectionItem = fromJson("""{"@type":"Recipe","name":"D","recipeInstructions":[{"@type":"HowToSection","name":"Dough","item":[{"@type":"HowToStep","text":"Knead"}]}]}""", "https://example.com/")
        assertEquals("# Dough\nKnead", sectionItem.directionsText)
    }
}
