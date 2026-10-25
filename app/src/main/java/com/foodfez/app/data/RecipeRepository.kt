package com.foodfez.app.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Stores recipes under Documents/FoodFez when possible, otherwise app external files.
 *
 * Layout:
 *   FoodFez/
 *     recipes/<id>.jpg          — recipe page / OCR source
 *     recipes/<id>.json
 *     food-pic/<id>.jpg         — dish photo for list thumbnails
 *     source-pic/<id>.jpg       — source cover / icon images
 *     config/common_tags.json
 *     config/sources.json
 *     config/options.json
 *     config/tag_groups.json
 *     config/shopping.json
 */
class RecipeRepository(private val context: Context) {

    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val _recipes = MutableStateFlow<List<Recipe>>(emptyList())
    val recipes: StateFlow<List<Recipe>> = _recipes.asStateFlow()

    private val _commonTags = MutableStateFlow(DEFAULT_COMMON_TAGS)
    val commonTags: StateFlow<List<String>> = _commonTags.asStateFlow()

    private val _tagGroups = MutableStateFlow(TagGroups.DEFAULT)
    val tagGroups: StateFlow<List<TagGroup>> = _tagGroups.asStateFlow()

    private val _sources = MutableStateFlow<List<SourceEntry>>(emptyList())
    val sources: StateFlow<List<SourceEntry>> = _sources.asStateFlow()

    private val _titleDisplayStyle = MutableStateFlow(TitleDisplayStyle.AS_ENTERED)
    val titleDisplayStyle: StateFlow<TitleDisplayStyle> = _titleDisplayStyle.asStateFlow()

    private val _favouritesToTop = MutableStateFlow(false)
    val favouritesToTop: StateFlow<Boolean> = _favouritesToTop.asStateFlow()

    private val _imageRotationMode = MutableStateFlow(ImageRotationMode.ALWAYS_PORTRAIT)
    val imageRotationMode: StateFlow<ImageRotationMode> = _imageRotationMode.asStateFlow()

    private val _shoppingCheckedKeys = MutableStateFlow<Set<String>>(emptySet())
    val shoppingCheckedKeys: StateFlow<Set<String>> = _shoppingCheckedKeys.asStateFlow()

    val rootDir: File by lazy { resolveRootDir() }

    private fun recipesDir(): File = File(rootDir, "recipes").also { it.mkdirs() }
    private fun foodPicDir(): File = File(rootDir, "food-pic").also { it.mkdirs() }
    private fun sourcePicDir(): File = File(rootDir, "source-pic").also { it.mkdirs() }
    private fun configDir(): File = File(rootDir, "config").also { it.mkdirs() }
    private fun tagsFile(): File = File(configDir(), "common_tags.json")
    private fun tagGroupsFile(): File = File(configDir(), "tag_groups.json")
    private fun sourcesFile(): File = File(configDir(), "sources.json")
    private fun optionsFile(): File = File(configDir(), "options.json")
    private fun shoppingFile(): File = File(configDir(), "shopping.json")

    fun initialize() {
        rootDir.mkdirs()
        recipesDir()
        foodPicDir()
        sourcePicDir()
        configDir()
        loadCommonTags()
        loadTagGroups()
        loadSources()
        loadOptions()
        loadShopping()
        reloadRecipes()
    }

    private fun resolveRootDir(): File {
        val publicDocs = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
        val publicRoot = File(publicDocs, "FoodFez")
        return try {
            if ((publicRoot.exists() || publicRoot.mkdirs()) && publicRoot.canWrite()) {
                publicRoot
            } else {
                fallbackRoot()
            }
        } catch (_: SecurityException) {
            fallbackRoot()
        }
    }

    private fun fallbackRoot(): File {
        val external = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
        val base = external ?: context.filesDir
        return File(base, "FoodFez").also { it.mkdirs() }
    }

    fun storagePathDescription(): String = rootDir.absolutePath

    fun reloadRecipes() {
        recipesDir()
        foodPicDir()
        val loaded = recipesDir()
            .listFiles { file -> file.extension.equals("json", ignoreCase = true) }
            ?.mapNotNull { file ->
                runCatching {
                    val raw = gson.fromJson(file.readText(), Recipe::class.java) ?: return@runCatching null
                    val normalized = raw.normalized()
                    if (normalized != raw) {
                        writeRecipe(normalized)
                    }
                    normalized
                }.getOrNull()
            }
            ?.sortedByDescending { it.updatedAt }
            .orEmpty()
        _recipes.value = loaded
        syncSourcesFromRecipes()
    }

    private fun loadOptions() {
        val file = optionsFile()
        if (!file.exists()) {
            _titleDisplayStyle.value = TitleDisplayStyle.AS_ENTERED
            _favouritesToTop.value = false
            _imageRotationMode.value = ImageRotationMode.ALWAYS_PORTRAIT
            return
        }
        val config = runCatching {
            gson.fromJson(file.readText(), AppOptionsConfig::class.java)
        }.getOrNull()
        _titleDisplayStyle.value = TitleDisplayStyle.fromId(config?.titleDisplayStyle)
        _favouritesToTop.value = config?.favouritesToTop == true
        _imageRotationMode.value = ImageRotationMode.fromId(config?.imageRotationMode)
    }

    private fun persistOptions() {
        optionsFile().writeText(
            gson.toJson(
                AppOptionsConfig(
                    titleDisplayStyle = _titleDisplayStyle.value.id,
                    favouritesToTop = _favouritesToTop.value,
                    imageRotationMode = _imageRotationMode.value.id
                )
            )
        )
    }

    fun setTitleDisplayStyle(style: TitleDisplayStyle) {
        _titleDisplayStyle.value = style
        persistOptions()
    }

    fun setFavouritesToTop(enabled: Boolean) {
        _favouritesToTop.value = enabled
        persistOptions()
    }

    fun setImageRotationMode(mode: ImageRotationMode) {
        _imageRotationMode.value = mode
        persistOptions()
    }

    private fun loadSources() {
        sourcePicDir()
        val file = sourcesFile()
        if (!file.exists()) {
            _sources.value = emptyList()
            return
        }
        val config = runCatching {
            gson.fromJson(file.readText(), SourcesConfig::class.java)
        }.getOrNull()
        _sources.value = config?.sources
            ?.map { it.copy(name = it.name.trim()) }
            ?.filter { it.name.isNotEmpty() }
            ?.sortedBy { it.name.lowercase() }
            .orEmpty()
    }

    private fun persistSources(entries: List<SourceEntry>) {
        val cleaned = entries
            .map { it.copy(name = it.name.trim()) }
            .filter { it.name.isNotEmpty() }
            .sortedBy { it.name.lowercase() }
        sourcesFile().writeText(gson.toJson(SourcesConfig(cleaned)))
        _sources.value = cleaned
    }

    /** Ensure every recipe source name has a catalog entry. */
    private fun syncSourcesFromRecipes() {
        val existing = _sources.value.toMutableList()
        var changed = false
        val recipeSources = _recipes.value
            .map { it.source.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
        for (name in recipeSources) {
            if (existing.none { it.name.equals(name, ignoreCase = true) }) {
                existing.add(
                    SourceEntry(
                        id = UUID.randomUUID().toString(),
                        name = name
                    )
                )
                changed = true
            }
        }
        if (changed) persistSources(existing)
    }

    fun knownSources(): List<String> {
        val fromCatalog = _sources.value.map { it.name.trim() }.filter { it.isNotEmpty() }
        val fromRecipes = _recipes.value
            .map { it.source.trim() }
            .filter { it.isNotEmpty() }
        return (fromCatalog + fromRecipes)
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
    }

    fun sourceImageFile(entry: SourceEntry): File? {
        val name = entry.imageFileName ?: return null
        return File(sourcePicDir(), name).takeIf { it.exists() }
    }

    fun findSourceByName(name: String): SourceEntry? {
        val needle = name.trim()
        if (needle.isEmpty()) return null
        return _sources.value.find { it.name.equals(needle, ignoreCase = true) }
    }

    fun getSource(id: String): SourceEntry? =
        _sources.value.find { it.id == id }

    fun ensureSource(name: String, imageUri: Uri? = null): SourceEntry {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Source name required" }
        val existing = findSourceByName(trimmed)
        if (existing != null) {
            if (imageUri != null) {
                return setSourceImage(existing.id, imageUri) ?: existing
            }
            return existing
        }
        val id = UUID.randomUUID().toString()
        val imageName = imageUri?.let { copySourcePic(id, it) }
        val entry = SourceEntry(id = id, name = trimmed, imageFileName = imageName)
        persistSources(_sources.value + entry)
        return entry
    }

    fun updateSource(
        sourceId: String,
        newName: String,
        imageUri: Uri? = null,
        clearImage: Boolean = false
    ): SourceEntry? {
        val current = _sources.value.find { it.id == sourceId } ?: return null
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return current

        val duplicate = _sources.value.find {
            it.id != sourceId && it.name.equals(trimmed, ignoreCase = true)
        }
        if (duplicate != null) {
            error("A source named \"$trimmed\" already exists")
        }

        var imageName = current.imageFileName
        if (clearImage) {
            current.imageFileName?.let { File(sourcePicDir(), it).delete() }
            imageName = null
        }
        if (imageUri != null) {
            current.imageFileName?.let { File(sourcePicDir(), it).delete() }
            imageName = copySourcePic(current.id, imageUri)
        }

        val renamed = current.name != trimmed
        val updated = current.copy(
            name = trimmed,
            imageFileName = imageName,
            updatedAt = System.currentTimeMillis()
        )
        persistSources(_sources.value.map { if (it.id == sourceId) updated else it })

        if (renamed) {
            for (recipe in _recipes.value) {
                if (recipe.source.equals(current.name, ignoreCase = true)) {
                    writeRecipe(recipe.copy(source = trimmed, updatedAt = System.currentTimeMillis()))
                }
            }
            reloadRecipes()
        }
        return updated
    }

    /**
     * Removes a source from the catalog and deletes its picture.
     * Only allowed when no recipes reference the source name.
     */
    fun deleteSource(sourceId: String) {
        val current = _sources.value.find { it.id == sourceId }
            ?: error("Source not found")
        val inUse = _recipes.value.any {
            it.source.equals(current.name, ignoreCase = true)
        }
        if (inUse) {
            error("Source still has recipes; remove or reassign them first")
        }
        current.imageFileName?.let { File(sourcePicDir(), it).delete() }
        persistSources(_sources.value.filter { it.id != sourceId })
    }

    fun setSourceImage(sourceId: String, uri: Uri): SourceEntry? {
        val current = _sources.value.find { it.id == sourceId } ?: return null
        current.imageFileName?.let { File(sourcePicDir(), it).delete() }
        val imageName = copySourcePic(current.id, uri)
        val updated = current.copy(
            imageFileName = imageName,
            updatedAt = System.currentTimeMillis()
        )
        persistSources(_sources.value.map { if (it.id == sourceId) updated else it })
        return updated
    }

    private fun copySourcePic(sourceId: String, uri: Uri): String {
        val fileName = "$sourceId.jpg"
        val outFile = File(sourcePicDir(), fileName)
        SourceImageStore.copyUriToJpeg(context, uri, outFile)
        return fileName
    }

    private fun Recipe.normalized(): Recipe {
        val migrated = migrateLegacyReference(this)
        @Suppress("UNNECESSARY_SAFE_CALL", "USELESS_ELVIS")
        val ingredientList = (migrated.ingredients ?: emptyList())
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        return migrated.copy(
            source = migrated.source.trim(),
            reference = migrated.reference.trim(),
            ingredients = ingredientList,
            tags = TagUtils.normalizeTags(migrated.tags),
            customTags = TagUtils.normalizeTags(migrated.customTags),
            excludedTags = TagUtils.normalizeTags(migrated.excludedTags)
        )
    }

    /**
     * Older builds stored "Book page 20" in reference. Split into source + page.
     */
    private fun migrateLegacyReference(recipe: Recipe): Recipe {
        if (recipe.source.isNotBlank()) return recipe
        val combined = Regex("""(?i)^(.+?)\s+page\s+(\d{1,4})$""")
            .matchEntire(recipe.reference.trim())
        if (combined != null) {
            return recipe.copy(
                source = combined.groupValues[1].trim(),
                reference = combined.groupValues[2]
            )
        }
        val pageOnly = Regex("""(?i)^page\s+(\d{1,4})$""")
            .matchEntire(recipe.reference.trim())
        if (pageOnly != null) {
            return recipe.copy(reference = pageOnly.groupValues[1])
        }
        return recipe
    }

    private fun loadCommonTags() {
        val file = tagsFile()
        if (!file.exists()) {
            saveCommonTags(DEFAULT_COMMON_TAGS)
            return
        }
        val config = runCatching {
            gson.fromJson(file.readText(), CommonTagsConfig::class.java)
        }.getOrNull()
        _commonTags.value = TagUtils.normalizeTags(
            config?.tags?.takeIf { it.isNotEmpty() } ?: DEFAULT_COMMON_TAGS
        )
    }

    fun saveCommonTags(tags: List<String>) {
        val previous = _commonTags.value
        val cleaned = TagUtils.normalizeTags(tags)
        tagsFile().writeText(gson.toJson(CommonTagsConfig(cleaned)))
        _commonTags.value = cleaned
        // Drop group members that are no longer common tags.
        saveTagGroups(
            _tagGroups.value.map { group ->
                group.copy(
                    tags = group.tags.filter { tag ->
                        cleaned.any { it.equals(tag, ignoreCase = true) }
                    }
                )
            }
        )

        val newlyAdded = cleaned.filter { tag ->
            previous.none { it.equals(tag, ignoreCase = true) }
        }
        applyCommonTagUpdates(newlyAdded)
    }

    /** Add non-time tags to the common list so they appear in filters / Manage tags. */
    fun ensureCommonTags(tags: Iterable<String>) {
        val additions = TagUtils.normalizeTags(tags)
            .filter { TagUtils.minutesFromTag(it) == null && !CookingMethods.isMethodTag(it) }
        if (additions.isEmpty()) return
        val merged = TagUtils.normalizeTags(_commonTags.value + additions)
        if (merged == _commonTags.value) return
        saveCommonTags(merged)
    }

    private fun loadTagGroups() {
        val file = tagGroupsFile()
        if (!file.exists()) {
            saveTagGroups(TagGroups.DEFAULT)
            return
        }
        val config = runCatching {
            gson.fromJson(file.readText(), TagGroupsConfig::class.java)
        }.getOrNull()
        _tagGroups.value = TagGroups.normalize(config?.groups.orEmpty())
    }

    fun saveTagGroups(groups: List<TagGroup>) {
        val cleaned = TagGroups.normalize(groups)
        tagGroupsFile().writeText(gson.toJson(TagGroupsConfig(cleaned)))
        _tagGroups.value = cleaned
        // Ensure group member tags exist in the common tag list.
        val members = cleaned.flatMap { it.tags }
        if (members.isNotEmpty()) {
            val merged = TagUtils.normalizeTags(_commonTags.value + members)
            if (merged != _commonTags.value) {
                tagsFile().writeText(gson.toJson(CommonTagsConfig(merged)))
                _commonTags.value = merged
            }
        }
    }

    fun ungroupedCommonTags(): List<String> =
        TagGroups.ungrouped(_commonTags.value, _tagGroups.value)

    private fun applyCommonTagUpdates(newlyAdded: List<String>) {
        val recipes = _recipes.value
        if (recipes.isEmpty() || newlyAdded.isEmpty()) return

        var changed = false
        for (recipe in recipes) {
            val ingredientText = recipe.ingredientLines().joinToString("\n")
            val matchedNew = newlyAdded.filter { tag ->
                !TagUtils.containsTag(recipe.excludedTags, tag) &&
                    TagUtils.textContainsTag(ingredientText, tag)
            }
            if (matchedNew.isEmpty()) continue
            val mergedAuto = TagUtils.normalizeTags(recipe.tags + matchedNew)
            if (mergedAuto != recipe.tags) {
                writeRecipe(
                    recipe.copy(
                        tags = mergedAuto,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                changed = true
            }
        }
        if (changed) reloadRecipes()
    }

    suspend fun importFromUri(
        uri: Uri,
        ocrText: String,
        parsed: ParsedRecipe,
        selectedTags: List<String> = parsed.tags,
        foodPicUri: Uri? = null
    ): Recipe = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val imageName = "$id.jpg"
        val imageFile = File(recipesDir(), imageName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(imageFile).use { output -> input.copyTo(output) }
        } ?: error("Could not read selected image")

        val foodPicName = foodPicUri?.let { copyFoodPic(id, it) }
        val autoTags = TagUtils.normalizeTags(parsed.tags)
        val recipe = Recipe(
            id = id,
            name = parsed.name,
            source = parsed.source,
            reference = parsed.reference,
            fullText = parsed.fullText.ifBlank { ocrText },
            tags = autoTags,
            imageFileName = imageName,
            foodPicFileName = foodPicName
        ).withSelectedTags(selectedTags)
        writeRecipe(recipe)
        ensureCommonTags(selectedTags)
        if (recipe.source.isNotBlank()) {
            ensureSource(recipe.source)
        }
        reloadRecipes()
        recipe
    }

    suspend fun importFromBitmap(
        bitmap: Bitmap,
        ocrText: String,
        parsed: ParsedRecipe,
        selectedTags: List<String> = parsed.tags,
        foodPicUri: Uri? = null
    ): Recipe = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val imageName = "$id.jpg"
        val imageFile = File(recipesDir(), imageName)
        FileOutputStream(imageFile).use { output ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)
        }
        val foodPicName = foodPicUri?.let { copyFoodPic(id, it) }
        val autoTags = TagUtils.normalizeTags(parsed.tags)
        val recipe = Recipe(
            id = id,
            name = parsed.name,
            source = parsed.source,
            reference = parsed.reference,
            fullText = parsed.fullText.ifBlank { ocrText },
            tags = autoTags,
            imageFileName = imageName,
            foodPicFileName = foodPicName
        ).withSelectedTags(selectedTags)
        writeRecipe(recipe)
        ensureCommonTags(selectedTags)
        if (recipe.source.isNotBlank()) {
            ensureSource(recipe.source)
        }
        reloadRecipes()
        recipe
    }

    fun updateRecipe(recipe: Recipe) {
        val updated = recipe.normalized().copy(updatedAt = System.currentTimeMillis())
        writeRecipe(updated)
        reloadRecipes()
    }

    fun updateRecipeMeta(
        recipeId: String,
        name: String,
        source: String,
        reference: String,
        selectedTags: List<String>
    ) {
        val recipe = getRecipe(recipeId) ?: return
        val trimmedSource = source.trim()
        updateRecipe(
            recipe.withSelectedTags(selectedTags).copy(
                name = name.trim().ifBlank { "Untitled recipe" },
                source = trimmedSource,
                reference = reference.trim()
            )
        )
        ensureCommonTags(selectedTags)
        if (trimmedSource.isNotEmpty()) {
            ensureSource(trimmedSource)
        }
    }

    fun setFavourite(recipeId: String, favourite: Boolean) {
        val recipe = getRecipe(recipeId) ?: return
        // Keep updatedAt so favouriting does not reorder the main list.
        writeRecipe(recipe.normalized().copy(favourite = favourite))
        reloadRecipes()
    }

    fun toggleFavourite(recipeId: String) {
        val recipe = getRecipe(recipeId) ?: return
        writeRecipe(recipe.normalized().copy(favourite = !recipe.favourite))
        reloadRecipes()
    }

    fun toggleShopping(recipeId: String) {
        val recipe = getRecipe(recipeId) ?: return
        writeRecipe(recipe.normalized().copy(shopping = !recipe.shopping))
        reloadRecipes()
    }

    fun setShopping(recipeId: String, shopping: Boolean) {
        val recipe = getRecipe(recipeId) ?: return
        writeRecipe(recipe.normalized().copy(shopping = shopping))
        reloadRecipes()
    }

    fun shoppingRecipes(): List<Recipe> = _recipes.value.filter { it.shopping }

    /** Unmark every recipe on the shopping list and clear tick state. */
    fun clearShoppingList() {
        var changed = false
        for (recipe in _recipes.value) {
            if (!recipe.shopping) continue
            writeRecipe(recipe.normalized().copy(shopping = false))
            changed = true
        }
        if (_shoppingCheckedKeys.value.isNotEmpty()) {
            _shoppingCheckedKeys.value = emptySet()
            persistShopping()
        }
        if (changed) reloadRecipes()
    }

    fun setShoppingItemChecked(key: String, checked: Boolean) {
        val next = if (checked) {
            _shoppingCheckedKeys.value + key
        } else {
            _shoppingCheckedKeys.value - key
        }
        _shoppingCheckedKeys.value = next
        persistShopping()
    }

    private fun loadShopping() {
        val file = shoppingFile()
        if (!file.exists()) {
            _shoppingCheckedKeys.value = emptySet()
            return
        }
        val config = runCatching {
            gson.fromJson(file.readText(), ShoppingListConfig::class.java)
        }.getOrNull()
        _shoppingCheckedKeys.value = config?.checkedKeys.orEmpty().toSet()
    }

    private fun persistShopping() {
        shoppingFile().writeText(
            gson.toJson(ShoppingListConfig(checkedKeys = _shoppingCheckedKeys.value.sorted()))
        )
    }

    suspend fun setFoodPic(recipeId: String, uri: Uri): Recipe? = withContext(Dispatchers.IO) {
        val recipe = getRecipe(recipeId) ?: return@withContext null
        recipe.foodPicFileName?.let { old ->
            File(foodPicDir(), old).delete()
        }
        val foodPicName = copyFoodPic(recipe.id, uri)
        val updated = recipe.copy(
            foodPicFileName = foodPicName,
            updatedAt = System.currentTimeMillis()
        )
        writeRecipe(updated)
        reloadRecipes()
        updated
    }

    suspend fun clearFoodPic(recipeId: String): Recipe? = withContext(Dispatchers.IO) {
        val recipe = getRecipe(recipeId) ?: return@withContext null
        recipe.foodPicFileName?.let { File(foodPicDir(), it).delete() }
        val updated = recipe.copy(foodPicFileName = null, updatedAt = System.currentTimeMillis())
        writeRecipe(updated)
        reloadRecipes()
        updated
    }

    private fun copyFoodPic(recipeId: String, uri: Uri): String {
        val fileName = "$recipeId.jpg"
        val outFile = File(foodPicDir(), fileName)
        ThumbnailImageStore.copyUriToJpeg(context, uri, outFile)
        return fileName
    }

    /**
     * Re-OCR every recipe image. [onProgress] is invoked on the main thread with
     * (completed, total) after each recipe is attempted.
     */
    suspend fun rescanAll(
        ocrService: OcrService,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): Int = withContext(Dispatchers.IO) {
        val common = _commonTags.value
        val recipes = _recipes.value
        val total = recipes.size
        withContext(Dispatchers.Main) { onProgress(0, total) }
        var updatedCount = 0
        recipes.forEachIndexed { index, recipe ->
            val image = imageFileFor(recipe)
            if (image.exists()) {
                runCatching {
                    val bitmap = android.graphics.BitmapFactory.decodeFile(image.absolutePath)
                        ?: error("Could not decode ${image.name}")
                    // Layout-aware OCR: column-ordered fullText + ingredients from
                    // the left column (avoids interleaved wrap lines in the list).
                    val ocrLines = ocrService.extractLines(bitmap)
                    val text = if (ocrLines.isNotEmpty()) {
                        OcrReadingOrder.toFullText(ocrLines)
                    } else {
                        ocrService.extractText(bitmap)
                    }
                    val ingredients = extractIngredientsForRescan(ocrLines, text)
                    val parsed = RecipeParser.parse(
                        text,
                        common,
                        sourceHint = "",
                        ingredients = ingredients
                    )
                    val refreshed = recipe.copy(
                        reference = parsed.reference.ifBlank { recipe.reference },
                        fullText = parsed.fullText.ifBlank { recipe.fullText },
                        ingredients = ingredients,
                        tags = TagUtils.normalizeTags(parsed.tags),
                        updatedAt = System.currentTimeMillis()
                    )
                    writeRecipe(refreshed)
                    updatedCount++
                }
            }
            withContext(Dispatchers.Main) { onProgress(index + 1, total) }
        }
        reloadRecipes()
        updatedCount
    }

    /** Deletes the recipe JSON, OCR page image, and food-pic thumbnail. */
    fun deleteRecipe(recipe: Recipe) {
        File(recipesDir(), "${recipe.id}.json").delete()
        File(recipesDir(), recipe.imageFileName).delete()
        recipe.foodPicFileName?.let { File(foodPicDir(), it).delete() }
        // Also clear any matching id.jpg in food-pic even if metadata was stale.
        File(foodPicDir(), "${recipe.id}.jpg").delete()
        reloadRecipes()
    }

    fun imageFileFor(recipe: Recipe): File = File(recipesDir(), recipe.imageFileName)

    fun foodPicFileFor(recipe: Recipe): File? {
        val name = recipe.foodPicFileName ?: return null
        val file = File(foodPicDir(), name)
        return file.takeIf { it.exists() }
    }

    /** Prefer food-pic for list thumbnails; fall back to the recipe page image. */
    fun listImageFileFor(recipe: Recipe): File {
        return foodPicFileFor(recipe) ?: imageFileFor(recipe)
    }

    fun getRecipe(id: String): Recipe? = _recipes.value.find { it.id == id }

    fun backupRestore(): BackupRestore = BackupRestore(
        context = context,
        rootDir = rootDir,
        onRestored = {
            loadCommonTags()
            loadTagGroups()
            loadSources()
            loadOptions()
            loadShopping()
            reloadRecipes()
        }
    )

    private fun writeRecipe(recipe: Recipe) {
        File(recipesDir(), "${recipe.id}.json").writeText(gson.toJson(recipe.normalized()))
    }

    /**
     * Prefer parsing the left OCR column with layout; fall back to plain fullText.
     */
    private fun extractIngredientsForRescan(ocrLines: List<OcrLine>, fullText: String): List<String> {
        val fromPlain = IngredientsParser.parsePlainText(fullText)
        if (ocrLines.isEmpty()) return fromPlain
        val left = OcrReadingOrder.ingredientColumnLines(ocrLines)
        val fromLayout = if (left.isNotEmpty()) {
            IngredientsParser.parse(left)
        } else {
            emptyList()
        }
        return when {
            fromLayout.size >= fromPlain.size && fromLayout.size >= 3 -> fromLayout
            fromPlain.size >= fromLayout.size && fromPlain.isNotEmpty() -> fromPlain
            fromLayout.isNotEmpty() -> fromLayout
            else -> fromPlain
        }
    }
}
