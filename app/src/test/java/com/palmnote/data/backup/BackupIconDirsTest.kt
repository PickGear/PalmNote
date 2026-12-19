package com.palmnote.data.backup

import android.app.Application
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.palmnote.data.db.AppDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * 整库备份/恢复必须覆盖四类自定义图标目录（wallet_icons / wallet_backgrounds /
 * book_icons / category_icons），否则跨设备恢复后 DB 里仍是绝对路径但文件丢失。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class BackupIconDirsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: AppDatabase
    private val createdFiles = mutableListOf<File>()

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
        createdFiles.forEach { it.delete() }
    }

    private fun placeIcon(dirName: String, fileName: String, bytes: ByteArray = byteArrayOf(1, 2, 3)): File {
        val dir = File(context.filesDir, dirName)
        val file = File(dir, fileName)
        dir.mkdirs()
        file.writeBytes(bytes)
        createdFiles.add(file)
        return file
    }

    @Test
    fun `整库备份 ZIP 打包四类自定义图标目录`() {
        val names = listOf(
            "wallet_icons" to "icon_bk_${System.nanoTime()}.jpg",
            "wallet_backgrounds" to "bg_bk_${System.nanoTime()}.jpg",
            "book_icons" to "icon_bk_${System.nanoTime()}.jpg",
            "category_icons" to "icon_bk_${System.nanoTime()}.jpg"
        )
        names.forEach { (dir, name) -> placeIcon(dir, name) }

        val backup = BackupManager().createBackup(context, db, null, BackupKind.MANUAL)
        try {
            assertEquals("PNB3", backup.inputStream().use { s -> ByteArray(4).also { s.read(it) } }
                .toString(Charsets.UTF_8))
            val raw = backup.readBytes()
            val zipBytes = raw.copyOfRange(4, raw.size - 32)
            val entries = ZipInputStream(zipBytes.inputStream()).use { zis ->
                val set = mutableSetOf<String>()
                var e = zis.nextEntry
                while (e != null) { set.add(e.name); zis.closeEntry(); e = zis.nextEntry }
                set
            }
            assertTrue(entries.any { it.startsWith("wallet-icons/icon_bk_") })
            assertTrue(entries.any { it.startsWith("wallet-backgrounds/bg_bk_") })
            assertTrue(entries.any { it.startsWith("book-icons/icon_bk_") })
            assertTrue(entries.any { it.startsWith("category-icons/icon_bk_") })
        } finally {
            backup.delete()
        }
    }

    @Test
    fun `恢复备份时四类自定义图标目录解压回 filesDir 对应位置`() {
        val stamp = System.nanoTime()
        val entries = listOf(
            "wallet-icons/icon_rs_$stamp.jpg" to "wallet_icons/icon_rs_$stamp.jpg",
            "wallet-backgrounds/bg_rs_$stamp.jpg" to "wallet_backgrounds/bg_rs_$stamp.jpg",
            "book-icons/icon_rs_$stamp.jpg" to "book_icons/icon_rs_$stamp.jpg",
            "category-icons/icon_rs_$stamp.jpg" to "category_icons/icon_rs_$stamp.jpg"
        )
        val backup = pnb3Backup("icons_$stamp.palmnote", entries.map { it.first to "img-$stamp" })

        BackupManager().restoreBackup(context, backup, null)

        entries.forEach { (_, relative) ->
            val restored = File(context.filesDir, relative)
            createdFiles.add(restored)
            assertTrue("恢复后应存在：$relative", restored.exists())
            assertEquals("img-$stamp", restored.readText())
        }
    }

    private fun pnb3Backup(fileName: String, entries: List<Pair<String, String>>): File {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zos ->
            entries.forEach { (name, body) ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(body.toByteArray())
                zos.closeEntry()
            }
        }
        val zipBytes = bos.toByteArray()
        val digest = MessageDigest.getInstance("SHA-256").digest(zipBytes)
        return tempFolder.newFile(fileName).apply {
            writeBytes("PNB3".toByteArray() + zipBytes + digest)
        }
    }
}
