package com.flauschcode.broccoli.ui.settings

import android.app.AlarmManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.flauschcode.broccoli.R
import com.flauschcode.broccoli.backup.v2.BackupSerializer
import com.flauschcode.broccoli.recipe.cooking.StepDurations
import com.flauschcode.broccoli.recipe.importing.scraper.NutritionFields
import com.flauschcode.broccoli.recipe.importing.scraper.RecipeScraper
import com.flauschcode.broccoli.recipe.sections.RecipeSections
import com.flauschcode.broccoli.ui.components.LoadingCover
import com.flauschcode.broccoli.ui.components.LocalMessages
import com.flauschcode.broccoli.ui.components.SectionTitle
import com.flauschcode.broccoli.ui.components.SegBlock
import com.flauschcode.broccoli.ui.cooking.CookingTimers
import com.flauschcode.broccoli.ui.cooking.TimersPanel
import com.flauschcode.broccoli.ui.editor.LinesEditor
import com.flauschcode.broccoli.ui.editor.editLine
import com.flauschcode.broccoli.ui.graph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.future.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup

/** One automatic check: PASS, WARN (works, but a setting limits it) or FAIL, with what it found. */
private enum class Outcome { PASS, WARN, FAIL }
private data class CheckResult(val name: Int, val outcome: Outcome, val detail: String)

/**
 * Checks the app on the phone itself. The automatic checks only read (recipes are converted in memory, nothing is
 * saved); the hands-on ones use the app's real components, so what works here works in the app.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SelfTestScreen(back: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val results = remember { mutableStateListOf<CheckResult>() }
    var running by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val messages = LocalMessages.current

    SettingsScaffold(stringResource(R.string.self_test), back) {
        // --- automatic ---
        item { SectionTitle(stringResource(R.string.self_test_auto)) }
        item {
            SegBlock(0, 1) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.self_test_auto_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (results.isNotEmpty()) {
                        val passed = results.count { it.outcome != Outcome.FAIL }
                        Text(stringResource(R.string.self_test_passed, passed, results.size), style = MaterialTheme.typography.titleMediumEmphasized)
                    }
                    results.forEach { ResultRow(it) }
                    Button(
                        enabled = !running, shapes = ButtonDefaults.shapes(),
                        onClick = {
                            running = true
                            results.clear()
                            scope.launch { runChecks(context).forEach { results.add(it) }; running = false }
                        },
                    ) {
                        Text(stringResource(when { running -> R.string.self_test_running; results.isEmpty() -> R.string.self_test_run; else -> R.string.self_test_run_again }))
                    }
                }
            }
        }

        // --- haptics ---
        item { SectionTitle(stringResource(R.string.self_test_haptics)) }
        item {
            SegBlock(0, 1) {
                Column(Modifier.padding(16.dp)) {
                    Hint(R.string.self_test_haptics_hint)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        listOf(
                            R.string.haptic_tick to HapticFeedbackType.SegmentTick,
                            R.string.haptic_on to HapticFeedbackType.ToggleOn,
                            R.string.haptic_off to HapticFeedbackType.ToggleOff,
                            R.string.haptic_confirm to HapticFeedbackType.Confirm,
                            R.string.haptic_long_press to HapticFeedbackType.LongPress,
                        ).forEach { (label, type) ->
                            FilledTonalButton(onClick = { haptics.performHapticFeedback(type) }, shapes = ButtonDefaults.shapes()) { Text(stringResource(label)) }
                        }
                    }
                }
            }
        }

        // --- snackbar ---
        item { SectionTitle(stringResource(R.string.self_test_snackbar)) }
        item {
            SegBlock(0, 1) {
                Column(Modifier.padding(16.dp)) {
                    Hint(R.string.self_test_snackbar_hint)
                    val text = stringResource(R.string.self_test_snackbar_text)
                    val undo = stringResource(R.string.undo)
                    val undone = stringResource(R.string.self_test_snackbar_undone)
                    FilledTonalButton(
                        onClick = { messages.undoable(text, undo, undo = { messages.show(undone) }) },
                        shapes = ButtonDefaults.shapes(), modifier = Modifier.padding(top = 8.dp),
                    ) { Text(stringResource(R.string.self_test_snackbar_show)) }
                }
            }
        }

        // --- import cover ---
        item { SectionTitle(stringResource(R.string.self_test_cover)) }
        item { CoverCheck() }

        // --- editor rows ---
        item { SectionTitle(stringResource(R.string.self_test_rows)) }
        item {
            val lines = remember { mutableStateListOf(editLine("200 g flour"), editLine("Topping", header = true), editLine("1 egg"), editLine("A pinch of salt")) }
            SegBlock(0, 1) {
                Column(Modifier.padding(16.dp)) {
                    Hint(R.string.self_test_rows_hint)
                    LinesEditor(lines, raw = false, itemLabel = stringResource(R.string.ingredient), addItem = stringResource(R.string.add_ingredient), numbered = false, modifier = Modifier.padding(top = 8.dp))
                }
            }
        }

        // --- timers ---
        item { SectionTitle(stringResource(R.string.self_test_timers)) }
        item {
            val timers by CookingTimers.timers.collectAsState()
            val labels = (1..3).map { stringResource(R.string.self_test_timer_label, it) }
            SegBlock(0, 1) {
                Column(Modifier.padding(vertical = 16.dp)) {
                    Box(Modifier.padding(horizontal = 16.dp)) { Hint(R.string.self_test_timers_hint) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        FilledTonalButton(
                            onClick = { labels.forEachIndexed { i, l -> CookingTimers.start(context, l, 30L * (i + 1)) } },
                            shapes = ButtonDefaults.shapes(),
                        ) { Text(stringResource(R.string.self_test_timers_start)) }
                        OutlinedButton(
                            onClick = { timers.filter { it.label in labels }.forEach { CookingTimers.stop(context, it.id) } },
                            enabled = timers.any { it.label in labels }, shapes = ButtonDefaults.shapes(),
                        ) { Text(stringResource(R.string.self_test_timers_stop)) }
                    }
                    TimersPanel()
                }
            }
        }

        // --- by eye ---
        item { SectionTitle(stringResource(R.string.self_test_by_eye)) }
        item {
            SegBlock(0, 1) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { Hint(R.string.self_test_by_eye_hint) }
                    listOf(R.string.eye_toolbar, R.string.eye_title, R.string.eye_back, R.string.eye_bars, R.string.eye_ticks, R.string.eye_volume).forEach { item ->
                        var done by rememberSaveable(item) { mutableStateOf(false) }
                        Row(
                            Modifier.fillMaxWidth().toggleable(done, role = Role.Checkbox) { done = it }.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = done, onCheckedChange = null, modifier = Modifier.padding(8.dp))
                            Text(stringResource(item), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
        item { Box(Modifier.height(24.dp)) }
    }
}

@Composable
private fun Hint(text: Int) {
    Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ResultRow(r: CheckResult) {
    val (icon, tint) = when (r.outcome) {
        Outcome.PASS -> Icons.Filled.CheckCircle to MaterialTheme.colorScheme.primary
        Outcome.WARN -> Icons.Filled.Warning to MaterialTheme.colorScheme.tertiary
        Outcome.FAIL -> Icons.Filled.Error to MaterialTheme.colorScheme.error
    }
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = r.outcome.name, tint = tint, modifier = Modifier.padding(top = 2.dp).size(20.dp))
        Column(Modifier.padding(start = 12.dp)) {
            Text(stringResource(r.name), style = MaterialTheme.typography.titleSmall)
            Text(r.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The real import cover over a field: any focus the field gets while covered means a tap leaked through. */
@Composable
private fun CoverCheck() {
    var covered by remember { mutableStateOf(false) }
    var verdict by remember { mutableStateOf<Boolean?>(null) }
    var text by remember { mutableStateOf("") }
    val interactions = remember { MutableInteractionSource() }
    LaunchedEffect(interactions) {
        interactions.interactions.collect { if (it is FocusInteraction.Focus && covered) verdict = false }
    }
    LaunchedEffect(covered) {
        if (covered) { delay(3000); covered = false; if (verdict == null) verdict = true }
    }
    SegBlock(0, 1) {
        Column(Modifier.padding(16.dp)) {
            Hint(R.string.self_test_cover_hint)
            Box(Modifier.fillMaxWidth().height(160.dp).padding(top = 8.dp)) {
                OutlinedTextField(text, { text = it }, label = { Text(stringResource(R.string.self_test_cover_field)) }, interactionSource = interactions, modifier = Modifier.fillMaxWidth().padding(top = 40.dp))
                LoadingCover(covered, null)
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                FilledTonalButton(onClick = { verdict = null; covered = true }, enabled = !covered, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.self_test_cover_start)) }
                verdict?.let { ok ->
                    Icon(if (ok) Icons.Filled.CheckCircle else Icons.Filled.Error, null, tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, modifier = Modifier.padding(start = 12.dp).size(20.dp))
                    Text(stringResource(if (ok) R.string.self_test_cover_blocked else R.string.self_test_cover_leaked), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

// --- the automatic checks ---

/** A small recipe page as sites publish it: JSON-LD for the data, a WPRM card for the ingredient groups. */
private const val SAMPLE_PAGE = """
<html><head><script type="application/ld+json">
{"@context":"https://schema.org","@type":"Recipe","name":"Self-test pizza","recipeYield":"2",
 "recipeIngredient":["300 g flour","200 ml water","1 tsp salt","100 g mozzarella","2 tbsp tomato sauce"],
 "recipeInstructions":[{"@type":"HowToSection","name":"Dough","itemListElement":[{"@type":"HowToStep","text":"Mix the flour, water and salt."},{"@type":"HowToStep","text":"Let it rest for 1 hour."}]},
  {"@type":"HowToSection","name":"Baking","itemListElement":[{"@type":"HowToStep","text":"Top and bake for 12 minutes."}]}]}
</script></head><body>
<div class="wprm-recipe-ingredient-group"><h4 class="wprm-recipe-group-name">Dough</h4><ul>
<li class="wprm-recipe-ingredient">300 g flour</li><li class="wprm-recipe-ingredient">200 ml water</li><li class="wprm-recipe-ingredient">1 tsp salt</li></ul></div>
<div class="wprm-recipe-ingredient-group"><h4 class="wprm-recipe-group-name">Topping</h4><ul>
<li class="wprm-recipe-ingredient">100 g mozzarella</li><li class="wprm-recipe-ingredient">2 tbsp tomato sauce</li></ul></div>
</body></html>
"""

private suspend fun runChecks(context: Context): List<CheckResult> = withContext(Dispatchers.Default) {
    val graph = context.graph
    fun check(name: Int, block: () -> CheckResult): CheckResult =
        try { block() } catch (e: Throwable) { CheckResult(name, Outcome.FAIL, e.javaClass.simpleName + ": " + (e.message ?: "")) }
    val out = mutableListOf<CheckResult>()

    // Every recipe goes to the backup format and back, in memory; the fields a restore needs must survive.
    val recipes = try { graph.recipeRepository().findAll().await() } catch (e: Throwable) { null }
    out += check(R.string.check_backup) {
        if (recipes == null) return@check CheckResult(R.string.check_backup, Outcome.FAIL, "Could not read the recipes")
        val broken = recipes.filter { r ->
            val back = BackupSerializer.fromJsonLd(BackupSerializer.toJsonLd(r, null))?.recipe
            // An empty field may be stored as null or as "", which mean the same: compare the text.
            fun same(a: String?, b: String?) = a.orEmpty() == b.orEmpty()
            back == null || !same(back.title, r.title) || !same(back.ingredients, r.ingredients) || !same(back.directions, r.directions) ||
                !same(back.notes, r.notes) || !same(back.nutritionalValues, r.nutritionalValues) || back.uuid != r.uuid || back.isFavorite != r.isFavorite
        }
        if (broken.isEmpty()) CheckResult(R.string.check_backup, Outcome.PASS, "${recipes.size} recipes survive a backup and restore unchanged")
        else CheckResult(R.string.check_backup, Outcome.FAIL, "${broken.size} would change, e.g. “${broken.first().title}”")
    }

    // A sample page is parsed offline: title, ingredient groups from the card, and direction sections.
    out += check(R.string.check_import) {
        val r = RecipeScraper(NutritionFields.ENGLISH).scrape(Jsoup.parse(SAMPLE_PAGE), "https://example.org/pizza")
            ?: return@check CheckResult(R.string.check_import, Outcome.FAIL, "The sample page gave no recipe")
        val ingredients = RecipeSections.ingredientSections(r.ingredientsText).mapNotNull { it.title }
        val directions = RecipeSections.directionSections(r.directions.joinToString("\n")).mapNotNull { it.title }
        val ok = r.title == "Self-test pizza" && ingredients == listOf("Dough", "Topping") && directions == listOf("Dough", "Baking")
        CheckResult(R.string.check_import, if (ok) Outcome.PASS else Outcome.FAIL, "“${r.title}”, ingredient groups $ingredients, sections $directions")
    }

    out += check(R.string.check_timers) {
        val found = StepDurations.find("Simmer for 10 minutes, then rest 1 hour").map { it.seconds }
        CheckResult(R.string.check_timers, if (found == listOf(600L, 3600L)) Outcome.PASS else Outcome.FAIL, "Found ${found.joinToString { StepDurations.format(it) }}")
    }

    out += check(R.string.check_scaling) {
        val doubled = graph.scaledQuantityBuilder().from("200", 2f)
        CheckResult(R.string.check_scaling, if (doubled.trim() == "400") Outcome.PASS else Outcome.FAIL, "200 × 2 = $doubled")
    }

    out += check(R.string.check_sections) {
        val s = RecipeSections.ingredientSections("# Dough\n200 g flour\n# Topping\n1 egg")
        val ok = s.map { it.title } == listOf("Dough", "Topping") && s.sumOf { it.items.size } == 2
        CheckResult(R.string.check_sections, if (ok) Outcome.PASS else Outcome.FAIL, s.joinToString { "${it.title}: ${it.items.size}" })
    }

    out += check(R.string.check_notifications) {
        val on = NotificationManagerCompat.from(context).areNotificationsEnabled()
        CheckResult(R.string.check_notifications, if (on) Outcome.PASS else Outcome.WARN, if (on) "Allowed" else "Off: timers still ring in the app, but not with the screen off")
    }

    out += check(R.string.check_alarms) {
        val exact = Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        CheckResult(R.string.check_alarms, if (exact) Outcome.PASS else Outcome.WARN, if (exact) "Allowed" else "Not allowed: a timer may ring a little late")
    }
    out
}
