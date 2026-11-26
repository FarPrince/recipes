package com.flauschcode.broccoli.recipe

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

suspend fun RecipeRepository.findById(id: Long): Recipe? = withContext(Dispatchers.IO) { findByIdBlocking(id) }
