package com.flauschcode.broccoli.ui

import kotlinx.serialization.Serializable

@Serializable object RecipesRoute
@Serializable object CategoriesRoute
@Serializable object SeasonsRoute
@Serializable data class DetailsRoute(val id: Long)
@Serializable data class EditorRoute(
    val id: Long = 0,
    val duplicateOf: Long = 0,
    val importUrl: String? = null,
    val sharedFile: String? = null,
)
@Serializable data class CookingRoute(val id: Long)
@Serializable object SettingsRoute
@Serializable object BackupRoute
@Serializable object AboutRoute
@Serializable object SupportRoute
