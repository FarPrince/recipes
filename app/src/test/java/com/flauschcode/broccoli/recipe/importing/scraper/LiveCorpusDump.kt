package com.flauschcode.broccoli.recipe.importing.scraper

import org.jsoup.Jsoup
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** Scrapes saved pages from SCRAPER_CORPUS (files `<id>.html` plus `urls.txt` with `id|url`) and writes `<id>.txt`. Skipped otherwise. */
class LiveCorpusDump {
    @Test
    fun dump() {
        val dir = System.getenv("SCRAPER_CORPUS")?.let(::File)
        assumeTrue(dir != null && dir.isDirectory)
        val labels = linkedMapOf("servingSize" to "Serving", "calories" to "Calories", "fatContent" to "Fat", "carbohydrateContent" to "Carbohydrates", "proteinContent" to "Protein")
        File(dir, "urls.txt").readLines().filter { it.contains('|') }.forEach { line ->
            val (id, url) = line.split('|', limit = 2)
            val html = File(dir, "$id.html").takeIf { it.exists() } ?: return@forEach
            val r = RecipeScraper(labels).scrape(Jsoup.parse(html, "UTF-8", url), url)
            File(dir, "$id.txt").writeText(
                if (r == null) "NULL\n" else buildString {
                    appendLine("title: ${r.title}"); appendLine("description: ${r.description}")
                    appendLine("servings: ${r.servings}"); appendLine("time: ${r.preparationTime}"); appendLine("image: ${r.imageUrl}")
                    appendLine("--- ingredients"); appendLine(r.ingredientsText)
                    appendLine("--- directions"); appendLine(r.directionsText)
                    appendLine("--- nutrition"); appendLine(r.nutritionalValues)
                    r.javaClass.declaredFields.firstOrNull { it.name == "notes" }?.let { it.isAccessible = true; appendLine("--- notes"); appendLine(it.get(r)) }
                },
            )
        }
    }
}
