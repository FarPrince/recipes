package com.flauschcode.broccoli.recipe.cooking

import org.junit.Assert.assertEquals
import org.junit.Test

class NutritionScalerTest {
    @Test
    fun `scales every number`() {
        assertEquals("Calories: 900 kcal, Protein 25 g, Fat 3 g", NutritionScaler.scale("Calories: 450 kcal, Protein 12.5 g, Fat 1.5 g", 2f))
    }

    @Test
    fun `rounds small values to one decimal and keeps decimal commas`() {
        assertEquals("Salt 0,8 g", NutritionScaler.scale("Salt 1,2 g", 2f / 3f))
        assertEquals("Fibre 1.3 g", NutritionScaler.scale("Fibre 2.5 g", 0.5f))
    }

    @Test
    fun `factor one leaves text alone`() {
        assertEquals("Calories: 450", NutritionScaler.scale("Calories: 450", 1f))
    }

    @Test
    fun `drops serving lines`() {
        assertEquals("Calories: 151 kcal\nFat: 12 g", NutritionScaler.withoutServingLines("Serving: 1 serving\nCalories: 151 kcal\nFat: 12 g"))
        assertEquals("798 calories\n56g fat", NutritionScaler.withoutServingLines("Per serving: \n798 calories\n56g fat"))
    }
}
