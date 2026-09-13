package com.foodfez.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class BackupRestore(
    private val context: Context,
    private val rootDir: File,
    private val onRestored: () -> Unit
) {

    suspend fun createBackup(destUri: Uri) = withContext(Dispatchers.IO) {
        // Make sure catalog folders exist so they are always present in the archive.
        listOf("recipes", "food-pic", "source-pic", "config").forEach { name ->
            File(rootDir, name).mkdirs()
        }

        context.contentResolver.openOutputStream(destUri)?.use { rawOut ->
            writeArchive(rootDir, buildMarkerText(rootDir), rawOut)
        } ?: error("Could not open backup destination")
    }

    suspend fun restoreBackup(sourceUri: Uri) = withContext(Dispatchers.IO) {
        val staging = File(context.cacheDir, "foodfez_restore_${System.currentTimeMillis()}")
        try {
            staging.mkdirs()
            context.contentResolver.openInputStream(sourceUri)?.use { rawIn ->
                extractArchive(rawIn, staging)
            } ?: error("Could not open backup file")

            val marker = findMarker(staging)
                ?: error("Not a Food Fez backup (missing ${AppInfo.BACKUP_MARKER_FILE})")
            if (!marker.contains("id=${AppInfo.BACKUP_MARKER_ID}")) {
                error("Backup marker is not a Food Fez brainfez archive")
            }

            val payload = findPayloadRoot(staging)
                ?: error("Backup has no FoodFez data folder")

            // Ensure source-pic comes across even if older backups nested oddly.
            if (rootDir.exists()) {
                rootDir.deleteRecursively()
            }
            rootDir.mkdirs()
            payload.copyRecursively(rootDir, overwrite = true)

            // Older / partial archives: copy source-pic if it landed beside payload.
            val stagedSourcePic = staging.walkTopDown()
                .firstOrNull { it.isDirectory && it.name == "source-pic" }
            val destSourcePic = File(rootDir, "source-pic")
            if (stagedSourcePic != null && stagedSourcePic.canonicalPath != destSourcePic.canonicalPath) {
                destSourcePic.mkdirs()
                stagedSourcePic.copyRecursively(destSourcePic, overwrite = true)
            }

            File(rootDir, "source-pic").mkdirs()
            File(rootDir, "food-pic").mkdirs()
            File(rootDir, "config").mkdirs()
            File(rootDir, "recipes").mkdirs()

            onRestored()
        } finally {
            staging.deleteRecursively()
        }
    }

    private fun buildMarkerText(root: File): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).format(Date())
        val sourcePics = File(root, "source-pic").listFiles()?.count { it.isFile } ?: 0
        val foodPics = File(root, "food-pic").listFiles()?.count { it.isFile } ?: 0
        val recipes = File(root, "recipes").listFiles()
            ?.count { it.isFile && it.extension.equals("json", true) } ?: 0
        val sourcesJson = File(root, "config/sources.json").exists()
        return buildString {
            appendLine("app=Food Fez")
            appendLine("id=${AppInfo.BACKUP_MARKER_ID}")
            appendLine("version=${AppInfo.VERSION}")
            appendLine("created=$stamp")
            appendLine("recipes=$recipes")
            appendLine("food_pics=$foodPics")
            appendLine("source_pics=$sourcePics")
            appendLine("sources_json=$sourcesJson")
        }
    }

    companion object {
        fun writeArchive(rootDir: File, markerText: String, output: OutputStream) {
            ZipOutputStream(BufferedOutputStream(output)).use { zip ->
                zip.putNextEntry(ZipEntry(AppInfo.BACKUP_MARKER_FILE))
                zip.write(markerText.toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                val archiveRoot = rootDir.name.ifBlank { "FoodFez" }
                // Always include the important subfolders explicitly.
                listOf("recipes", "food-pic", "source-pic", "config").forEach { folder ->
                    val dir = File(rootDir, folder)
                    dir.mkdirs()
                    addDirectoryToZip(zip, dir, "$archiveRoot/$folder")
                }
                // Any other top-level files under rootDir (future-proof).
                rootDir.listFiles()
                    ?.filter { it.isFile }
                    ?.forEach { file ->
                        zip.putNextEntry(ZipEntry("$archiveRoot/${file.name}"))
                        FileInputStream(file).use { input -> input.copyTo(zip) }
                        zip.closeEntry()
                    }
            }
        }

        fun extractArchive(input: InputStream, destDir: File) {
            ZipInputStream(BufferedInputStream(input)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val outFile = safeZipFile(destDir, entry.name)
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { output -> zip.copyTo(output) }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }

        fun addDirectoryToZip(zip: ZipOutputStream, dir: File, basePath: String) {
            val children = dir.listFiles().orEmpty()
            if (children.isEmpty()) {
                zip.putNextEntry(ZipEntry(if (basePath.endsWith("/")) basePath else "$basePath/"))
                zip.closeEntry()
                return
            }
            for (child in children) {
                val entryName = "$basePath/${child.name}"
                if (child.isDirectory) {
                    addDirectoryToZip(zip, child, entryName)
                } else {
                    zip.putNextEntry(ZipEntry(entryName))
                    FileInputStream(child).use { input -> input.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }

        fun findMarker(staging: File): String? {
            val direct = File(staging, AppInfo.BACKUP_MARKER_FILE)
            if (direct.exists()) return direct.readText()
            return staging.walkTopDown()
                .firstOrNull { it.isFile && it.name == AppInfo.BACKUP_MARKER_FILE }
                ?.readText()
        }

        fun findPayloadRoot(staging: File): File? {
            val named = File(staging, "FoodFez")
            if (named.isDirectory) return named
            val recipes = staging.walkTopDown().firstOrNull {
                it.isDirectory && it.name == "recipes"
            } ?: return null
            return recipes.parentFile
        }

        fun safeZipFile(destDir: File, entryName: String): File {
            val target = File(destDir, entryName)
            val destPath = destDir.canonicalPath
            val targetPath = target.canonicalPath
            if (!targetPath.startsWith(destPath + File.separator) && targetPath != destPath) {
                error("Illegal zip entry: $entryName")
            }
            return target
        }
    }

    private fun findMarker(staging: File) = Companion.findMarker(staging)
    private fun findPayloadRoot(staging: File) = Companion.findPayloadRoot(staging)
}

/** Shared helper used by repository when persisting source covers. */
object SourceImageStore {
    fun copyUriToJpeg(context: Context, uri: Uri, outFile: File) {
        outFile.parentFile?.mkdirs()
        var wrote = 0L
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(outFile).use { output ->
                wrote = input.copyTo(output)
            }
        }
        if (wrote <= 0L || !outFile.exists() || outFile.length() == 0L) {
            val bitmap = decodeBitmap(context, uri)
                ?: error("Could not read source picture")
            FileOutputStream(outFile).use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)) {
                    error("Could not compress source picture")
                }
            }
        }
        require(outFile.exists() && outFile.length() > 0L) {
            "Source picture was not saved"
        }
    }

    private fun decodeBitmap(context: Context, uri: Uri): Bitmap? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source)
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
            }
        }.getOrNull()
    }
}
