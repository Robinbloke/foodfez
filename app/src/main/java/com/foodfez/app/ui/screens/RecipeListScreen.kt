package com.foodfez.app.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.foodfez.app.R
import com.foodfez.app.data.CookingMethods
import com.foodfez.app.data.OcrService
import com.foodfez.app.data.Recipe
import com.foodfez.app.data.RecipeRepository
import com.foodfez.app.data.TagGroups
import com.foodfez.app.data.TagUtils
import com.foodfez.app.data.TitleDisplay
import com.foodfez.app.data.TitleDisplayStyle
import com.foodfez.app.ui.components.EditRecipeMetaDialog
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeListScreen(
    repository: RecipeRepository,
    ocrService: OcrService,
    onAdd: () -> Unit,
    onAddBySource: () -> Unit,
    onAddToSource: (String) -> Unit,
    onOpen: (String) -> Unit,
    onManageTags: () -> Unit,
    onSources: () -> Unit,
    onOptions: () -> Unit,
    onShopping: () -> Unit,
    onHelp: () -> Unit,
    onAbout: () -> Unit,
    pendingSourceFilter: String? = null,
    onPendingSourceFilterConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sourceMenuWidth = (LocalConfiguration.current.screenWidthDp - 24).dp
    val recipes by repository.recipes.collectAsState()
    val commonTags by repository.commonTags.collectAsState()
    val tagGroups by repository.tagGroups.collectAsState()
    val titleStyle by repository.titleDisplayStyle.collectAsState()
    val favouritesToTop by repository.favouritesToTop.collectAsState()
    val sources by repository.sources.collectAsState()
    var selectedTags by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf(emptySet())
    }
    var selectedGroupIds by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf(emptySet())
    }
    var focusedGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    var favouritesOnly by rememberSaveable { mutableStateOf(false) }
    var titleSearch by rememberSaveable { mutableStateOf("") }
    var searchDialogOpen by remember { mutableStateOf(false) }
    var selectedSources by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf(emptySet())
    }
    var maxMinutes by rememberSaveable { mutableStateOf<Int?>(null) }
    var selectedMethods by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf(emptySet())
    }
    var sourceMenuOpen by remember { mutableStateOf(false) }
    var timeMenuOpen by remember { mutableStateOf(false) }
    var methodMenuOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var editingRecipe by remember { mutableStateOf<Recipe?>(null) }
    var rescanning by remember { mutableStateOf(false) }
    var rescanDone by remember { mutableIntStateOf(0) }
    var rescanTotal by remember { mutableIntStateOf(0) }
    var addChooserOpen by remember { mutableStateOf(false) }
    var pickSourceOpen by remember { mutableStateOf(false) }
    var scrollFavouriteId by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(pendingSourceFilter) {
        val source = pendingSourceFilter ?: return@LaunchedEffect
        selectedSources = setOf(source)
        onPendingSourceFilterConsumed()
    }
    var backupBusy by remember { mutableStateOf(false) }

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            backupBusy = true
            runCatching {
                repository.backupRestore().createBackup(uri)
            }.onSuccess {
                Toast.makeText(context, "Backup saved", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Backup failed: ${it.message}", Toast.LENGTH_LONG).show()
            }
            backupBusy = false
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            backupBusy = true
            runCatching {
                repository.backupRestore().restoreBackup(uri)
            }.onSuccess {
                Toast.makeText(context, "Restore complete", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Restore failed: ${it.message}", Toast.LENGTH_LONG).show()
            }
            backupBusy = false
        }
    }

    val filtered = remember(
        recipes,
        selectedTags,
        selectedGroupIds,
        tagGroups,
        favouritesOnly,
        titleSearch,
        selectedSources,
        maxMinutes,
        selectedMethods,
        favouritesToTop,
        titleStyle
    ) {
        val needle = titleSearch.trim()
        val matched = recipes.filter { recipe ->
            val effective = recipe.effectiveTags()
            val selectedGroups = tagGroups.filter { group ->
                selectedGroupIds.any { it.equals(group.id, ignoreCase = true) }
            }
            val tagsOk = TagGroups.matchesFilters(effective, selectedTags, selectedGroups)
            val favOk = !favouritesOnly || recipe.favourite
            val sourceOk = selectedSources.isEmpty() ||
                selectedSources.any { recipe.source.equals(it, ignoreCase = true) }
            val timeOk = maxMinutes == null || run {
                val minutes = TagUtils.recipeMinutes(effective)
                minutes != null && minutes <= maxMinutes!!
            }
            val methodOk = CookingMethods.recipeMatchesFilter(recipe, selectedMethods)
            val titleOk = needle.isEmpty() ||
                recipe.name.contains(needle, ignoreCase = true) ||
                TitleDisplay.format(recipe.name, titleStyle).contains(needle, ignoreCase = true)
            favOk && tagsOk && sourceOk && timeOk && methodOk && titleOk
        }
        if (favouritesToTop) {
            matched.sortedByDescending { it.favourite }
        } else {
            matched
        }
    }

    LaunchedEffect(filtered, scrollFavouriteId) {
        val id = scrollFavouriteId ?: return@LaunchedEffect
        val index = filtered.indexOfFirst { it.id == id }
        if (index < 0) return@LaunchedEffect
        listState.animateScrollToItem(index)
        scrollFavouriteId = null
    }

    val sourceOptions = remember(recipes) { repository.knownSources() }
    val ungroupedTags = remember(commonTags, tagGroups) {
        TagGroups.ungrouped(commonTags, tagGroups)
    }
    val leafTags = remember(focusedGroupId, tagGroups, ungroupedTags) {
        val focused = focusedGroupId?.let { id ->
            tagGroups.find { it.id.equals(id, ignoreCase = true) }
        }
        focused?.tags ?: ungroupedTags
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_app_icon),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Text("Food Fez")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                ),
                actions = {
                    IconButton(onClick = onShopping) {
                        Icon(Icons.Default.ShoppingCart, contentDescription = "Shopping list")
                    }
                    IconButton(onClick = onHelp) {
                        Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = "Help")
                    }
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "More")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Manage tags") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.Label, null) },
                            onClick = {
                                menuOpen = false
                                onManageTags()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Manage sources") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.MenuBook, null) },
                            onClick = {
                                menuOpen = false
                                onSources()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Rescan") },
                            leadingIcon = { Icon(Icons.Default.Refresh, null) },
                            enabled = !rescanning && recipes.isNotEmpty(),
                            onClick = {
                                menuOpen = false
                                scope.launch {
                                    rescanning = true
                                    rescanDone = 0
                                    rescanTotal = recipes.size
                                    val count = runCatching {
                                        repository.rescanAll(ocrService) { done, total ->
                                            rescanDone = done
                                            rescanTotal = total
                                        }
                                    }.getOrElse {
                                        Toast.makeText(
                                            context,
                                            "Rescan failed: ${it.message}",
                                            Toast.LENGTH_LONG
                                        ).show()
                                        0
                                    }
                                    rescanning = false
                                    Toast.makeText(
                                        context,
                                        "Rescanned $count recipe(s). Custom tags kept.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Backup") },
                            leadingIcon = { Icon(Icons.Default.Backup, null) },
                            enabled = !backupBusy,
                            onClick = {
                                menuOpen = false
                                val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                                backupLauncher.launch("foodfez-backup-$stamp.zip")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Restore") },
                            leadingIcon = { Icon(Icons.Default.Restore, null) },
                            enabled = !backupBusy,
                            onClick = {
                                menuOpen = false
                                restoreLauncher.launch(arrayOf("application/zip", "*/*"))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Options") },
                            leadingIcon = { Icon(Icons.Default.Settings, null) },
                            onClick = {
                                menuOpen = false
                                onOptions()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Help") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.HelpOutline, null) },
                            onClick = {
                                menuOpen = false
                                onHelp()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("About") },
                            leadingIcon = { Icon(Icons.Default.Info, null) },
                            onClick = {
                                menuOpen = false
                                onAbout()
                            }
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { addChooserOpen = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add recipe")
            }
        }
    ) { padding ->
        if (searchDialogOpen) {
            AlertDialog(
                onDismissRequest = { searchDialogOpen = false },
                title = { Text("Search titles") },
                text = {
                    OutlinedTextField(
                        value = titleSearch,
                        onValueChange = { titleSearch = it },
                        label = { Text("Recipe title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    TextButton(onClick = { searchDialogOpen = false }) {
                        Text("Done")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { titleSearch = "" },
                        enabled = titleSearch.isNotEmpty()
                    ) {
                        Text("Clear")
                    }
                }
            )
        }
        if (addChooserOpen) {
            AlertDialog(
                onDismissRequest = { addChooserOpen = false },
                title = { Text("Add") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Single recipe, or pages from a source.")
                        TextButton(
                            onClick = {
                                addChooserOpen = false
                                onAdd()
                            }
                        ) { Text("Add recipe") }
                        TextButton(
                            onClick = {
                                addChooserOpen = false
                                onAddBySource()
                            }
                        ) { Text("Add by new source") }
                        TextButton(
                            onClick = {
                                addChooserOpen = false
                                if (sources.isEmpty()) {
                                    Toast.makeText(
                                        context,
                                        "No sources yet — use Add by new source first",
                                        Toast.LENGTH_LONG
                                    ).show()
                                } else {
                                    pickSourceOpen = true
                                }
                            }
                        ) { Text("Add to existing source") }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { addChooserOpen = false }) { Text("Cancel") }
                }
            )
        }
        if (pickSourceOpen) {
            AlertDialog(
                onDismissRequest = { pickSourceOpen = false },
                title = { Text("Choose source") },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        sources.forEach { source ->
                            TextButton(
                                onClick = {
                                    pickSourceOpen = false
                                    onAddToSource(source.id)
                                }
                            ) {
                                Text(TitleDisplay.format(source.name, titleStyle))
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { pickSourceOpen = false }) { Text("Cancel") }
                }
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (rescanning) {
                val fraction = if (rescanTotal <= 0) {
                    0f
                } else {
                    (rescanDone.toFloat() / rescanTotal.toFloat()).coerceIn(0f, 1f)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (rescanTotal > 0) {
                            "Rescanning recipes… $rescanDone / $rescanTotal"
                        } else {
                            "Rescanning recipes…"
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            val titleSearchActive = titleSearch.isNotBlank()
            val sourceActive = selectedSources.isNotEmpty()
            val timeActive = maxMinutes != null
            val filtersActive = favouritesOnly ||
                titleSearchActive ||
                selectedTags.isNotEmpty() ||
                selectedGroupIds.isNotEmpty() ||
                sourceActive ||
                timeActive ||
                selectedMethods.isNotEmpty()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = false,
                    enabled = filtersActive,
                    onClick = {
                        favouritesOnly = false
                        titleSearch = ""
                        selectedTags = emptySet()
                        selectedGroupIds = emptySet()
                        focusedGroupId = null
                        selectedSources = emptySet()
                        maxMinutes = null
                        selectedMethods = emptySet()
                    },
                    label = {
                        Icon(
                            imageVector = Icons.Default.Block,
                            contentDescription = "Clear filters",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
                Box {
                    FilterChip(
                        selected = sourceActive,
                        onClick = { sourceMenuOpen = true },
                        label = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                                contentDescription = "Filter by source",
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                        )
                    )
                    DropdownMenu(
                        expanded = sourceMenuOpen,
                        onDismissRequest = { sourceMenuOpen = false },
                        modifier = Modifier.width(sourceMenuWidth)
                    ) {
                        DropdownMenuItem(
                            text = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text("Any", modifier = Modifier.weight(1f))
                                    if (selectedSources.isEmpty()) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            },
                            onClick = { selectedSources = emptySet() }
                        )
                        sourceOptions.forEach { source ->
                            val selected = selectedSources.any {
                                it.equals(source, ignoreCase = true)
                            }
                            val entry = repository.findSourceByName(source)
                            val imageFile = entry?.let { repository.sourceImageFile(it) }
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        if (imageFile != null) {
                                            AsyncImage(
                                                model = imageFile,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.MenuBook,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        Text(
                                            text = TitleDisplay.format(source, titleStyle),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (selected) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    selectedSources = if (selected) {
                                        selectedSources.filterNot {
                                            it.equals(source, ignoreCase = true)
                                        }.toSet()
                                    } else {
                                        selectedSources + source
                                    }
                                }
                            )
                        }
                    }
                }
                Box {
                    FilterChip(
                        selected = timeActive,
                        onClick = { timeMenuOpen = true },
                        label = {
                            Icon(
                                imageVector = Icons.Outlined.Timer,
                                contentDescription = "Filter by max time",
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                        )
                    )
                    DropdownMenu(
                        expanded = timeMenuOpen,
                        onDismissRequest = { timeMenuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Any time") },
                            onClick = {
                                maxMinutes = null
                                timeMenuOpen = false
                            }
                        )
                        TagUtils.TIME_FILTER_OPTIONS.forEach { minutes ->
                            DropdownMenuItem(
                                text = { Text(TagUtils.formatCookingTimeLabel(minutes)) },
                                onClick = {
                                    maxMinutes = minutes
                                    timeMenuOpen = false
                                }
                            )
                        }
                    }
                }
                FilterChip(
                    selected = favouritesOnly,
                    onClick = { favouritesOnly = !favouritesOnly },
                    label = {
                        Icon(
                            imageVector = if (favouritesOnly) {
                                Icons.Default.Favorite
                            } else {
                                Icons.Default.FavoriteBorder
                            },
                            contentDescription = "Favourites",
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                        selectedLeadingIconColor = Color(0xFFC23B22)
                    )
                )
                FilterChip(
                    selected = titleSearchActive,
                    onClick = { searchDialogOpen = true },
                    label = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search titles",
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                    )
                )
                Box {
                    val methodToolbarIcon = when {
                        selectedMethods.size == 1 ->
                            methodFilterIconRes(selectedMethods.first())
                        else -> R.drawable.method_any
                    }
                    val methodsActive = selectedMethods.isNotEmpty()
                    val methodIconTint = ColorFilter.tint(
                        if (methodsActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        blendMode = BlendMode.SrcIn
                    )
                    FilterChip(
                        selected = methodsActive,
                        onClick = { methodMenuOpen = true },
                        label = {
                            Image(
                                painter = painterResource(methodToolbarIcon),
                                contentDescription = "Filter by method",
                                modifier = Modifier.size(20.dp),
                                colorFilter = methodIconTint
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                    DropdownMenu(
                        expanded = methodMenuOpen,
                        onDismissRequest = { methodMenuOpen = false },
                        modifier = Modifier.widthIn(min = 280.dp)
                    ) {
                        DropdownMenuItem(
                            text = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.method_any),
                                        contentDescription = null,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Text("Any", modifier = Modifier.weight(1f))
                                    if (selectedMethods.isEmpty()) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            },
                            onClick = { selectedMethods = emptySet() }
                        )
                        CookingMethods.FILTER_MENU_OPTIONS.forEach { method ->
                            val selected = selectedMethods.any {
                                it.equals(method, ignoreCase = true)
                            }
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(methodFilterIconRes(method)),
                                            contentDescription = null,
                                            modifier = Modifier.size(32.dp)
                                        )
                                        Text(
                                            CookingMethods.displayLabel(method),
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (selected) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    selectedMethods = if (selected) {
                                        selectedMethods.filterNot {
                                            it.equals(method, ignoreCase = true)
                                        }.toSet()
                                    } else {
                                        selectedMethods + method
                                    }
                                }
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tagGroups.forEach { group ->
                    val groupSelected = selectedGroupIds.any {
                        it.equals(group.id, ignoreCase = true)
                    }
                    val focused = focusedGroupId?.equals(group.id, ignoreCase = true) == true
                    FilterChip(
                        selected = groupSelected || focused,
                        onClick = {
                            if (focused) {
                                selectedGroupIds = if (groupSelected) {
                                    selectedGroupIds.filterNot {
                                        it.equals(group.id, ignoreCase = true)
                                    }.toSet()
                                } else {
                                    selectedGroupIds + group.id
                                }
                            } else {
                                focusedGroupId = group.id
                            }
                        },
                        label = { Text(group.name) }
                    )
                }
                FilterChip(
                    selected = focusedGroupId == null,
                    onClick = { focusedGroupId = null },
                    label = { Text("Other") }
                )
            }
            if (leafTags.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    leafTags.forEach { tag ->
                        val selected = TagUtils.containsTag(selectedTags, tag)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedTags = if (selected) {
                                    selectedTags.filterNot {
                                        it.equals(tag, ignoreCase = true)
                                    }.toSet()
                                } else {
                                    TagUtils.normalizeTags(selectedTags + tag).toSet()
                                }
                            },
                            label = { Text(tag) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (recipes.isEmpty()) {
                            "No recipes yet.\nAdd a picture to get started."
                        } else {
                            "No recipes match the selected filters."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        top = 12.dp,
                        end = 12.dp,
                        bottom = 58.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { recipe ->
                        RecipeCard(
                            recipe = recipe,
                            imageFile = repository.listImageFileFor(recipe),
                            titleStyle = titleStyle,
                            onClick = { onOpen(recipe.id) },
                            onEdit = { editingRecipe = recipe },
                            onToggleFavourite = {
                                val favouriting = !recipe.favourite
                                repository.toggleFavourite(recipe.id)
                                if (favouritesToTop && favouriting) {
                                    scrollFavouriteId = recipe.id
                                }
                            },
                            onToggleShopping = {
                                repository.toggleShopping(recipe.id)
                            }
                        )
                    }
                }
            }
        }
    }

    editingRecipe?.let { recipe ->
        EditRecipeMetaDialog(
            recipe = recipe,
            repository = repository,
            commonTags = commonTags,
            onDismiss = { editingRecipe = null },
            onSave = { result ->
                scope.launch {
                    repository.updateRecipeMeta(
                        recipe.id,
                        result.name,
                        result.source,
                        result.reference,
                        result.selectedTags
                    )
                    when {
                        result.clearFoodPic -> repository.clearFoodPic(recipe.id)
                        result.foodPicUri != null -> repository.setFoodPic(recipe.id, result.foodPicUri)
                    }
                    editingRecipe = null
                }
            },
            onDelete = {
                repository.deleteRecipe(recipe)
                editingRecipe = null
            }
        )
    }
}

@Composable
private fun RecipeCard(
    recipe: Recipe,
    imageFile: java.io.File,
    titleStyle: TitleDisplayStyle,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onToggleFavourite: () -> Unit,
    onToggleShopping: () -> Unit
) {
    val tags = recipe.effectiveTags()
    val displayName = TitleDisplay.format(recipe.name, titleStyle)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = imageFile,
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (recipe.displayReferenceLine(titleStyle).isNotBlank()) {
                    Text(
                        text = recipe.displayReferenceLine(titleStyle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val method = CookingMethods.methodFromTags(tags)
                val methodForIcon = method ?: CookingMethods.NONE
                val minutes = TagUtils.recipeMinutes(tags)
                val timeLabel = minutes?.let { TagUtils.formatCookingTimeLabel(it) }
                val otherTags = CookingMethods.withoutMethodTags(TagUtils.withoutTimeTags(tags))
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Image(
                        painter = painterResource(methodFilterIconRes(methodForIcon)),
                        contentDescription = CookingMethods.displayLabel(methodForIcon),
                        modifier = Modifier.size(24.dp),
                        colorFilter = ColorFilter.tint(
                            MaterialTheme.colorScheme.secondary,
                            blendMode = BlendMode.SrcIn
                        )
                    )
                    val textParts = buildList {
                        if (timeLabel != null) add(timeLabel)
                        addAll(otherTags)
                    }
                    if (textParts.isNotEmpty()) {
                        Text(
                            text = textParts.joinToString(" · "),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clickable(onClick = onEdit),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = "Edit title and tags",
                        modifier = Modifier.size(18.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clickable(onClick = onToggleShopping),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (recipe.shopping) {
                            Icons.Default.ShoppingCart
                        } else {
                            Icons.Outlined.ShoppingCart
                        },
                        contentDescription = if (recipe.shopping) {
                            "Remove from shopping list"
                        } else {
                            "Add to shopping list"
                        },
                        tint = if (recipe.shopping) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clickable(onClick = onToggleFavourite),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (recipe.favourite) {
                            Icons.Default.Favorite
                        } else {
                            Icons.Default.FavoriteBorder
                        },
                        contentDescription = if (recipe.favourite) {
                            "Remove from favourites"
                        } else {
                            "Add to favourites"
                        },
                        tint = if (recipe.favourite) {
                            Color(0xFFC23B22)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private val StringSetSaver = Saver<Set<String>, ArrayList<String>>(
    save = { ArrayList(it) },
    restore = { it.toSet() }
)

private fun methodFilterIconRes(method: String): Int {
    return when (CookingMethods.compact(method)) {
        "airfryer" -> R.drawable.method_air_fryer
        "fryingpan", "frypan" -> R.drawable.method_frying_pan
        "grill", "grilling" -> R.drawable.method_grill
        "microwave" -> R.drawable.method_microwave
        "oven" -> R.drawable.method_oven
        "pressurecooker", "instantpot" -> R.drawable.method_pressure_cooker
        "saucepan" -> R.drawable.method_saucepan
        "slowcooker", "crockpot" -> R.drawable.method_slow_cooker
        "steaming", "steam", "steamed" -> R.drawable.method_steaming
        "none", "other" -> R.drawable.method_none
        else -> R.drawable.method_any
    }
}
