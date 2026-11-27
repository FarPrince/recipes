package com.flauschcode.broccoli.recipe.importing.scraper

/** What the scraper found on a page, before images are downloaded. Ingredient and direction lines may contain `# ` section headers. */
data class ScrapedRecipe(
    val title: String = "",
    val description: String = "",
    val servings: String = "",
    val preparationTime: String = "",
    val ingredients: List<String> = emptyList(),
    val directions: List<String> = emptyList(),
    val nutritionalValues: String = "",
    val notes: String = "",
    val imageUrl: String? = null,
    val source: String = "",
) {
    val ingredientsText: String get() = ingredients.joinToString("\n")
    val directionsText: String get() = directions.joinToString("\n")
}

/** Labels for nutrition lines, keyed by the schema.org property (`servingSize`, `calories`, ...). */
typealias NutritionLabels = Map<String, String>

/** Every NutritionInformation property, in the order nutrition labels print them. Translated labels override these. */
object NutritionFields {
    val ENGLISH: NutritionLabels = linkedMapOf(
        "servingSize" to "Serving",
        "calories" to "Calories",
        "fatContent" to "Fat",
        "saturatedFatContent" to "Saturated fat",
        "unsaturatedFatContent" to "Unsaturated fat",
        "transFatContent" to "Trans fat",
        "carbohydrateContent" to "Carbohydrates",
        "sugarContent" to "Sugar",
        "fiberContent" to "Fiber",
        "proteinContent" to "Protein",
        "cholesterolContent" to "Cholesterol",
        "sodiumContent" to "Sodium",
    )

    /** All fields, in [ENGLISH] order, with [labels] taking precedence. */
    fun merged(labels: NutritionLabels): NutritionLabels = LinkedHashMap(ENGLISH).apply { putAll(labels) }
}
