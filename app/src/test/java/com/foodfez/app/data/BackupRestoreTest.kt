package com.foodfez.app.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream

class BackupRestoreTest {

    @Test
    fun archiveIncludesSourcePicAndSourcesJson() {
        val root = createTempDir(prefix = "FoodFez")
        try {
            File(root, "recipes").mkdirs()
            File(root, "food-pic").mkdirs()
            val sourcePic = File(root, "source-pic").also { it.mkdirs() }
            val config = File(root, "config").also { it.mkdirs() }

            File(sourcePic, "abc.jpg").writeBytes(byteArrayOf(1, 2, 3, 4, 5))
            File(config, "sources.json").writeText(
                """{"sources":[{"id":"abc","name":"Test Book","imageFileName":"abc.jpg"}]}"""
            )
            File(root, "recipes/r1.json").writeText("""{"id":"r1","name":"Soup","imageFileName":"r1.jpg"}""")

            val bytes = ByteArrayOutputStream()
            BackupRestore.writeArchive(
                rootDir = root,
                markerText = "app=Food Fez\nid=brainfez\nversion=0.8\nsource_pics=1\n",
                output = bytes
            )

            val names = linkedSetOf<String>()
            ZipInputStream(ByteArrayInputStream(bytes.toByteArray())).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    names.add(entry.name)
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }

            assertTrue(names.contains(AppInfo.BACKUP_MARKER_FILE))
            assertTrue(
                names.any { it.endsWith("source-pic/abc.jpg") }
            )
            assertTrue(
                names.any { it.endsWith("config/sources.json") }
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun restoreFindsPayloadWithSourcePic() {
        val root = createTempDir(prefix = "FoodFez")
        val staging = createTempDir(prefix = "staging")
        try {
            File(root, "source-pic").mkdirs()
            File(root, "source-pic/x.jpg").writeBytes(byteArrayOf(9, 9, 9))
            File(root, "recipes").mkdirs()
            File(root, "recipes/a.json").writeText("{}")
            File(root, "config").mkdirs()
            File(root, "config/sources.json").writeText("""{"sources":[]}""")

            val bytes = ByteArrayOutputStream()
            BackupRestore.writeArchive(root, "id=brainfez\n", bytes)
            BackupRestore.extractArchive(ByteArrayInputStream(bytes.toByteArray()), staging)

            val payload = BackupRestore.findPayloadRoot(staging)
            assertTrue(payload != null)
            assertTrue(File(payload, "source-pic/x.jpg").exists())
            assertTrue(File(payload, "config/sources.json").exists())
        } finally {
            root.deleteRecursively()
            staging.deleteRecursively()
        }
    }
}
