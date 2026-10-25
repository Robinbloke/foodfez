package com.foodfez.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.foodfez.app.data.OcrService
import com.foodfez.app.data.RecipeRepository
import com.foodfez.app.ui.screens.AboutScreen
import com.foodfez.app.ui.screens.AddBySourceScreen
import com.foodfez.app.ui.screens.AddRecipeScreen
import com.foodfez.app.ui.screens.HelpScreen
import com.foodfez.app.ui.screens.ManageTagsScreen
import com.foodfez.app.ui.screens.OptionsScreen
import com.foodfez.app.ui.screens.RecipeDetailScreen
import com.foodfez.app.ui.screens.RecipeListScreen
import com.foodfez.app.ui.screens.ShoppingListScreen
import com.foodfez.app.ui.screens.SourcesScreen

private const val FILTER_SOURCE_KEY = "filter_source"

object Routes {
    const val LIST = "list"
    const val ADD = "add"
    const val ADD_BY_SOURCE = "add_by_source"
    const val ADD_TO_SOURCE = "add_to_source/{sourceId}"
    const val DETAIL = "detail/{recipeId}"
    const val TAGS = "tags"
    const val SOURCES = "sources"
    const val OPTIONS = "options"
    const val SHOPPING = "shopping"
    const val HELP = "help"
    const val ABOUT = "about"

    fun detail(id: String) = "detail/$id"
    fun addToSource(sourceId: String) = "add_to_source/$sourceId"
}

@Composable
fun FoodFezNavHost(
    repository: RecipeRepository,
    ocrService: OcrService
) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Routes.LIST) {
        composable(Routes.LIST) { entry ->
            val pendingSourceFilter by entry.savedStateHandle
                .getStateFlow<String?>(FILTER_SOURCE_KEY, null)
                .collectAsState()
            RecipeListScreen(
                repository = repository,
                ocrService = ocrService,
                onAdd = { navController.navigate(Routes.ADD) },
                onAddBySource = { navController.navigate(Routes.ADD_BY_SOURCE) },
                onAddToSource = { sourceId ->
                    navController.navigate(Routes.addToSource(sourceId))
                },
                onOpen = { id -> navController.navigate(Routes.detail(id)) },
                onManageTags = { navController.navigate(Routes.TAGS) },
                onSources = { navController.navigate(Routes.SOURCES) },
                onOptions = { navController.navigate(Routes.OPTIONS) },
                onShopping = { navController.navigate(Routes.SHOPPING) },
                onHelp = { navController.navigate(Routes.HELP) },
                onAbout = { navController.navigate(Routes.ABOUT) },
                pendingSourceFilter = pendingSourceFilter,
                onPendingSourceFilterConsumed = {
                    entry.savedStateHandle.remove<String>(FILTER_SOURCE_KEY)
                }
            )
        }
        composable(Routes.ADD) {
            AddRecipeScreen(
                repository = repository,
                ocrService = ocrService,
                onAddBySource = { navController.navigate(Routes.ADD_BY_SOURCE) },
                onDone = { id ->
                    navController.popBackStack()
                    if (id != null) navController.navigate(Routes.detail(id))
                },
                onCancel = { navController.popBackStack() }
            )
        }
        composable(Routes.ADD_BY_SOURCE) {
            AddBySourceScreen(
                repository = repository,
                ocrService = ocrService,
                onDone = {
                    navController.popBackStack(Routes.LIST, inclusive = false)
                },
                onCancel = { navController.popBackStack() }
            )
        }
        composable(
            route = Routes.ADD_TO_SOURCE,
            arguments = listOf(navArgument("sourceId") { type = NavType.StringType })
        ) { entry ->
            val sourceId = entry.arguments?.getString("sourceId").orEmpty()
            AddBySourceScreen(
                repository = repository,
                ocrService = ocrService,
                existingSourceId = sourceId,
                onDone = {
                    navController.popBackStack(Routes.LIST, inclusive = false)
                },
                onCancel = { navController.popBackStack() }
            )
        }
        composable(
            route = Routes.DETAIL,
            arguments = listOf(navArgument("recipeId") { type = NavType.StringType })
        ) { entry ->
            val id = entry.arguments?.getString("recipeId").orEmpty()
            RecipeDetailScreen(
                recipeId = id,
                repository = repository,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.TAGS) {
            ManageTagsScreen(
                repository = repository,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.SOURCES) {
            SourcesScreen(
                repository = repository,
                ocrService = ocrService,
                onBack = { navController.popBackStack() },
                onSelectSource = { sourceName ->
                    navController.getBackStackEntry(Routes.LIST)
                        .savedStateHandle[FILTER_SOURCE_KEY] = sourceName
                    navController.popBackStack()
                }
            )
        }
        composable(Routes.OPTIONS) {
            OptionsScreen(
                repository = repository,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.SHOPPING) {
            ShoppingListScreen(
                repository = repository,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.HELP) {
            HelpScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.ABOUT) {
            AboutScreen(
                repository = repository,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
