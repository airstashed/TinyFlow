package com.tinyflow.app

import com.tinyflow.app.models.ModelCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelCatalogTest {

    @Test
    fun defaultEnglishPackIsBundled() {
        val pack = ModelCatalog.findPack(ModelCatalog.DEFAULT_PACK)
        assertNotNull(pack)
        assertTrue(pack!!.bundled)
        assertTrue(pack.languages.any { it.code == "en" })
    }

    @Test
    fun catalogHasUniquePackFilesAndValidUrls() {
        val files = ModelCatalog.packs.map { it.fileName }
        assertEquals(files.size, files.toSet().size)
        ModelCatalog.packs.forEach { pack ->
            assertTrue(pack.fileName.endsWith(".tzf"))
            assertTrue(pack.downloadUrl.startsWith("https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models/"))
            assertTrue(pack.languages.isNotEmpty())
        }
    }

    @Test
    fun totalLanguagesCoversSeventyFivePlus() {
        val total = ModelCatalog.packs.sumOf { it.languages.size }
        assertTrue("Expected >= 75 language entries, got $total", total >= 75)
    }
}
