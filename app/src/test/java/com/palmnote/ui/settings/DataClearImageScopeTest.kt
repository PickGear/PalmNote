package com.palmnote.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * 清数据删图的归属边界：清任一模块时，其余模块的用户图片必须原样保留。
 * 历史 bug 是 clearImagesDir() 无差别删光 filesDir/images —— 清账单会带走物品照片。
 * 这里只测纯文件挑选逻辑，不构造 ViewModel（避开 Robolectric 原生运行时）。
 */
class DataClearImageScopeTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun imagesDir(vararg names: String): File =
        tempFolder.newFolder("images").also { dir ->
            names.forEach { File(dir, it).createNewFile() }
        }

    @Test
    fun clearingBillsOnlyDeletesBillImages() {
        val dir = imagesDir("bill_a.jpg", "asset_b.jpg", "demo_c.webp", "imported.jpg")
        val toDelete = imageFilesToClear(dir, setOf(IMAGE_PREFIX_BILL))

        assertEquals(listOf("bill_a.jpg"), toDelete.map { it.name })
        toDelete.forEach { it.delete() }
        assertTrue(File(dir, "asset_b.jpg").exists())
        assertTrue(File(dir, "demo_c.webp").exists())
        assertTrue(File(dir, "imported.jpg").exists())
    }

    @Test
    fun clearingAssetsKeepsBillAndDemoImages() {
        val dir = imagesDir("bill_a.jpg", "asset_b.jpg", "asset_c.jpg", "demo_d.webp")
        val toDelete = imageFilesToClear(dir, setOf(IMAGE_PREFIX_ASSET))

        assertEquals(setOf("asset_b.jpg", "asset_c.jpg"), toDelete.map { it.name }.toSet())
        toDelete.forEach { it.delete() }
        assertTrue(File(dir, "bill_a.jpg").exists())
        assertTrue(File(dir, "demo_d.webp").exists())
    }

    @Test
    fun clearAllDeletesEveryImageFile() {
        val dir = imagesDir("bill_a.jpg", "asset_b.jpg", "demo_c.webp", "imported.jpg")
        assertEquals(4, imageFilesToClear(dir, null).size)
    }

    @Test
    fun emptyPrefixSetDeletesNothing() {
        val dir = imagesDir("bill_a.jpg", "asset_b.jpg")
        assertEquals(emptyList<File>(), imageFilesToClear(dir, emptySet()))
    }

    @Test
    fun subdirectoriesAreNeverDeleted() {
        val dir = imagesDir("asset_a.jpg")
        File(dir, "asset_sub").mkdirs()
        assertEquals(listOf("asset_a.jpg"), imageFilesToClear(dir, setOf(IMAGE_PREFIX_ASSET)).map { it.name })
        assertEquals(1, imageFilesToClear(dir, null).size)
    }

    @Test
    fun missingDirectoryReturnsEmptyList() {
        assertEquals(emptyList<File>(), imageFilesToClear(File(tempFolder.root, "absent"), null))
    }
}
