package com.flauschcode.broccoli.ui.seasons

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.flauschcode.broccoli.R
import com.flauschcode.broccoli.seasons.SeasonalFood
import com.flauschcode.broccoli.ui.components.EmptyState
import com.flauschcode.broccoli.ui.components.SegItem
import com.flauschcode.broccoli.ui.graph
import kotlinx.coroutines.launch
import java.text.Collator
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle

@Composable
fun SeasonsScreen(pick: (SeasonalFood) -> Unit, configure: () -> Unit, settings: () -> Unit) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val calendar = remember { context.graph.seasonalCalendarHolder().get().orElse(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.seasonal_calendar)) },
                actions = { IconButton(onClick = settings) { Icon(Icons.Outlined.Settings, stringResource(R.string.settings)) } },
            )
        },
    ) { padding ->
        if (calendar == null) {
            EmptyState(
                Icons.Filled.Eco, stringResource(R.string.seasonal_calendar), stringResource(R.string.seasons_not_configured_message), Modifier.padding(padding),
                action = { Button(onClick = configure, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.configure_seasons_action)) } },
            )
            return@Scaffold
        }
        val months = Month.entries
        val pager = rememberPagerState(initialPage = LocalDate.now().monthValue - 1) { months.size }
        val scope = rememberCoroutineScope()
        val collator = remember(locale) { Collator.getInstance(locale) }
        Column(Modifier.padding(top = padding.calculateTopPadding())) {
            PrimaryScrollableTabRow(selectedTabIndex = pager.currentPage, edgePadding = 16.dp) {
                months.forEachIndexed { i, m ->
                    Tab(selected = pager.currentPage == i, onClick = { scope.launch { pager.animateScrollToPage(i) } }, text = { Text(m.getDisplayName(TextStyle.FULL_STANDALONE, locale)) })
                }
            }
            HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                val foods = remember(page) { calendar.getSeasonalFoodFor(months[page]).sortedWith(compareBy(collator) { it.name }) }
                LazyColumn(contentPadding = PaddingValues(16.dp), modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(foods, key = { _, f -> f.name }) { i, food ->
                        SegItem(
                            i, foods.size, food.name,
                            supporting = monthsRange(food, locale),
                            leading = { Icon(Icons.Filled.Eco, null, tint = MaterialTheme.colorScheme.primary) },
                            onClick = { pick(food) },
                        )
                    }
                }
            }
        }
    }
}

private fun monthsRange(food: SeasonalFood, locale: java.util.Locale): String? {
    val months = food.months
    if (months.isNullOrEmpty()) return null
    val first = months.first().getDisplayName(TextStyle.SHORT_STANDALONE, locale)
    val last = months.last().getDisplayName(TextStyle.SHORT_STANDALONE, locale)
    return if (months.size == 1) first else "$first – $last"
}
