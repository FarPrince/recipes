package com.flauschcode.broccoli.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import com.flauschcode.broccoli.BuildConfig
import com.flauschcode.broccoli.R
import com.flauschcode.broccoli.ui.components.SectionTitle
import com.flauschcode.broccoli.ui.components.SegItem
import com.flauschcode.broccoli.ui.graph
import com.flauschcode.broccoli.ui.theme.ThemeMode
import com.flauschcode.broccoli.ui.theme.ThemePrefs
import com.mikepenz.aboutlibraries.LibsBuilder

@Composable
private fun SettingsScaffold(title: String, back: () -> Unit, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(title) },
                navigationIcon = { IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp), modifier = Modifier.fillMaxSize(), content = content)
    }
}

@Composable
fun SettingsScreen(back: () -> Unit, backup: () -> Unit, about: () -> Unit, support: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    val categories = context.graph.categoryRepository()
    val preferredOptions = listOf(categories.allRecipesCategory, categories.seasonalRecipesCategory, categories.favoritesCategory)
    var preferred by rememberPreference("preferred-category") { it.getString("preferred-category", null) }
    var themeMode by rememberPreference(ThemePrefs.MODE) { ThemeMode.of(it.getString(ThemePrefs.MODE, null)) }
    var dynamic by rememberPreference(ThemePrefs.DYNAMIC) { it.getBoolean(ThemePrefs.DYNAMIC, true) }
    var pureBlack by rememberPreference(ThemePrefs.PURE_BLACK) { it.getBoolean(ThemePrefs.PURE_BLACK, false) }
    var region by rememberPreference("seasonal-calendar-region") { it.getString("seasonal-calendar-region", null) }
    var languages by rememberPreference("seasonal-calendar-languages") { it.getStringSet("seasonal-calendar-languages", emptySet())!!.toSet() }
    var dialog by remember { mutableStateOf<String?>(null) }

    val regionLabels = stringArrayResource(R.array.region_labels).toList()
    val regionValues = stringArrayResource(R.array.region_values).toList()
    val languageLabels = stringArrayResource(R.array.language_labels).toList()
    val languageValues = stringArrayResource(R.array.language_values).toList()
    val themeLabels = listOf(stringResource(R.string.system_default), stringResource(R.string.light), stringResource(R.string.dark))

    SettingsScaffold(stringResource(R.string.settings), back) {
        item { SectionTitle(stringResource(R.string.general_settings)) }
        item {
            val current = preferredOptions.firstOrNull { it.categoryId.toString() == preferred } ?: preferredOptions[0]
            SegItem(0, 4, stringResource(R.string.preferred_category), supporting = current.name, leading = { Icon(Icons.Outlined.Category, null) }, onClick = { dialog = "preferred" })
        }
        item { SegItem(1, 4, stringResource(R.string.design), supporting = themeLabels[ThemeMode.entries.indexOf(themeMode)], leading = { Icon(Icons.Outlined.BrightnessMedium, null) }, onClick = { dialog = "theme" }) }
        item {
            SegItem(
                2, 4, stringResource(R.string.dynamic_color), supporting = stringResource(if (Build.VERSION.SDK_INT >= 31) R.string.dynamic_color_summary else R.string.dynamic_color_unavailable),
                leading = { Icon(Icons.Outlined.Palette, null) },
                trailing = { Switch(checked = dynamic && Build.VERSION.SDK_INT >= 31, enabled = Build.VERSION.SDK_INT >= 31, onCheckedChange = { v -> prefs.edit { putBoolean(ThemePrefs.DYNAMIC, v) }; dynamic = v }) },
            )
        }
        item {
            SegItem(
                3, 4, stringResource(R.string.pure_black), supporting = stringResource(R.string.pure_black_summary),
                leading = { Icon(Icons.Outlined.Contrast, null) },
                trailing = { Switch(checked = pureBlack, onCheckedChange = { v -> prefs.edit { putBoolean(ThemePrefs.PURE_BLACK, v) }; pureBlack = v }) },
            )
        }

        item { SectionTitle(stringResource(R.string.seasonal_calendar)) }
        item {
            SegItem(0, 2, stringResource(R.string.region), supporting = regionValues.indexOf(region).takeIf { it >= 0 }?.let { regionLabels[it] } ?: "–",
                leading = { Icon(Icons.Outlined.Place, null) }, onClick = { dialog = "region" })
        }
        item {
            val summary = languageValues.mapIndexedNotNull { i, v -> languageLabels[i].takeIf { v in languages } }.joinToString(", ").ifEmpty { stringResource(R.string.no_language_set_message) }
            SegItem(1, 2, stringResource(R.string.languages_of_recipes), supporting = summary, leading = { Icon(Icons.Outlined.Language, null) }, onClick = { dialog = "languages" })
        }

        item { SectionTitle(stringResource(R.string.data)) }
        item { SegItem(0, 1, stringResource(R.string.backup_and_restore), supporting = stringResource(R.string.backup_settings_summary), leading = { Icon(Icons.Outlined.Backup, null) }, onClick = backup) }

        item { SectionTitle(stringResource(R.string.about_the_app)) }
        item { SegItem(0, 2, stringResource(R.string.about_the_app), supporting = BuildConfig.VERSION_NAME, leading = { Icon(Icons.Outlined.Info, null) }, onClick = about) }
        item { SegItem(1, 2, stringResource(R.string.support_the_app), leading = { Icon(Icons.Outlined.Favorite, null) }, onClick = support) }
    }

    when (dialog) {
        "preferred" -> SingleChoiceDialog(
            stringResource(R.string.preferred_category), preferredOptions.map { it.name },
            preferredOptions.indexOfFirst { it.categoryId.toString() == preferred }.coerceAtLeast(0),
            onPick = { i -> prefs.edit { putString("preferred-category", preferredOptions[i].categoryId.toString()) }; preferred = preferredOptions[i].categoryId.toString(); dialog = null },
            onDismiss = { dialog = null },
        )
        "theme" -> SingleChoiceDialog(
            stringResource(R.string.design), themeLabels, ThemeMode.entries.indexOf(themeMode),
            onPick = { i ->
                val mode = ThemeMode.entries[i]
                prefs.edit { putString(ThemePrefs.MODE, mode.value) }
                themeMode = mode
                AppCompatDelegate.setDefaultNightMode(
                    when (mode) { ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO; ThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES; else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM },
                )
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        "region" -> SingleChoiceDialog(
            stringResource(R.string.region), regionLabels, regionValues.indexOf(region),
            onPick = { i -> prefs.edit { putString("seasonal-calendar-region", regionValues[i]) }; region = regionValues[i]; dialog = null },
            onDismiss = { dialog = null },
        )
        "languages" -> MultiChoiceDialog(
            stringResource(R.string.languages_of_recipes), languageLabels,
            languageValues.indices.filter { languageValues[it] in languages }.toSet(),
            onDone = { chosen ->
                val set = chosen.map { languageValues[it] }.toSet()
                prefs.edit { putStringSet("seasonal-calendar-languages", set) }
                languages = set
                dialog = null
            },
            onDismiss = { dialog = null },
        )
    }
}

@Composable
fun AboutScreen(back: () -> Unit) {
    val context = LocalContext.current
    fun open(url: String) = context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    SettingsScaffold(stringResource(R.string.about_the_app), back) {
        item {
            Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                Text(stringResource(R.string.about_fork))
            }
        }
        item { SectionTitle(stringResource(R.string.help)) }
        item { SegItem(0, 3, stringResource(R.string.version), supporting = BuildConfig.VERSION_NAME, leading = { Icon(Icons.Outlined.Info, null) }) }
        item { SegItem(1, 3, stringResource(R.string.source_code_fork), supporting = stringResource(R.string.link_to_fork), leading = { Icon(Icons.Outlined.Code, null) }, trailing = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, null) }, onClick = { open(context.getString(R.string.link_to_fork)) }) }
        item { SegItem(2, 3, stringResource(R.string.source_code_upstream), supporting = stringResource(R.string.link_to_github), leading = { Icon(Icons.Outlined.Code, null) }, trailing = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, null) }, onClick = { open(context.getString(R.string.link_to_github)) }) }
        item { SectionTitle(stringResource(R.string.legal_policies)) }
        item { SegItem(0, 2, stringResource(R.string.open_source_licenses), supporting = stringResource(R.string.open_source_licenses_text), leading = { Icon(Icons.Outlined.Gavel, null) }, onClick = { LibsBuilder().withActivityTitle(context.getString(R.string.open_source_licenses)).start(context) }) }
        item { SegItem(1, 2, stringResource(R.string.privacy_policy), supporting = stringResource(R.string.privacy_policy_summary), leading = { Icon(Icons.Outlined.PrivacyTip, null) }, onClick = { open(context.getString(R.string.privacy_policy_url)) }) }
    }
}

@Composable
fun SupportScreen(back: () -> Unit) {
    SettingsScaffold(stringResource(R.string.support_the_app), back) {
        item { com.flauschcode.broccoli.support.SupportContent() }
    }
}
