package com.flauschcode.broccoli.ui.categories

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asFlow
import androidx.lifecycle.viewModelScope
import com.flauschcode.broccoli.R
import com.flauschcode.broccoli.category.Category
import com.flauschcode.broccoli.di.ApplicationComponent
import com.flauschcode.broccoli.ui.components.EmptyState
import com.flauschcode.broccoli.ui.components.SegItem
import com.flauschcode.broccoli.ui.editor.CategoryNameDialog
import com.flauschcode.broccoli.ui.graphViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

class CategoriesViewModel(graph: ApplicationComponent) : ViewModel() {
    private val repository = graph.categoryRepository()
    val categories = repository.findAll().asFlow().stateIn(viewModelScope, SharingStarted.Eagerly, null)
    fun save(category: Category) { repository.insertOrUpdate(category) }
    fun delete(category: Category) = repository.delete(category)
}

@Composable
fun CategoriesScreen(open: (Category) -> Unit, settings: () -> Unit) {
    val vm = graphViewModel { CategoriesViewModel(it) }
    val categories by vm.categories.collectAsState()
    var editing by remember { mutableStateOf<Category?>(null) }
    var deleting by remember { mutableStateOf<Category?>(null) }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.categories)) },
                actions = { IconButton(onClick = settings) { Icon(Icons.Outlined.Settings, stringResource(R.string.settings)) } },
                scrollBehavior = scroll,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editing = Category("") },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text(stringResource(R.string.add_category)) },
            )
        },
    ) { padding ->
        val list = categories ?: return@Scaffold
        if (list.isEmpty()) {
            EmptyState(Icons.Outlined.Category, stringResource(R.string.no_categories_message), stringResource(R.string.add_first_category), Modifier.padding(padding))
            return@Scaffold
        }
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = 112.dp), modifier = Modifier.fillMaxSize()) {
            itemsIndexed(list, key = { _, c -> c.categoryId }) { i, c ->
                SegItem(
                    i, list.size, c.name,
                    leading = { Icon(Icons.Outlined.Label, null, tint = MaterialTheme.colorScheme.primary) },
                    trailing = { IconButton(onClick = { editing = c }) { Icon(Icons.Outlined.Edit, stringResource(R.string.edit_category)) } },
                    onClick = { open(c) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }

    editing?.let { c ->
        CategoryNameDialog(
            title = stringResource(if (c.categoryId == 0L) R.string.add_category else R.string.edit_category),
            initial = c.name,
            onDismiss = { editing = null },
            onConfirm = { name -> vm.save(Category(c.categoryId, name)); editing = null },
            extra = if (c.categoryId != 0L) ({
                TextButton(onClick = { deleting = c; editing = null }) { Text(stringResource(R.string.delete_action), color = MaterialTheme.colorScheme.error) }
            }) else null,
        )
    }
    deleting?.let { c ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            icon = { Icon(Icons.Filled.Delete, null) },
            title = { Text(stringResource(R.string.delete_category_question)) },
            text = { Text(c.name) },
            confirmButton = { TextButton(onClick = { vm.delete(c); deleting = null }) { Text(stringResource(R.string.delete_action), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
}
