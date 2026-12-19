package com.palmnote.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * 图片回收的路径提取与删除边界。
 *
 * 两条已经被实现踩过的坑，这里逐个锁住：
 * ① 首版正则只捕获 `/files/images/…` 片段，`File(片段)` 不是绝对路径、也不在
 *   `filesDir/images` 下，边界检查全部跳过——回收等于没做；
 * ② 只认 `/` 分隔符时，Robolectric 在 Windows 宿主上给出的反斜杠路径匹配不到，
 *   本地测试与 CI 结论相反。
 */
class LifeImageFilesTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `pathsIn 提取三种载荷形态的完整绝对路径`() {
        // IMAGE 多选：对象数组被序列化成字符串存进 fieldsData（内部带转义引号）
        val arrayPayload = """{"photos":"[{\"p\":\"/data/user/0/com.palmnote/files/images/a.jpg\"}]"}"""
        // MAP 底图 underlay
        val underlayPayload = """{"underlay":"/data/user/0/com.palmnote/files/images/b.png","pins":[]}"""
        // 旧单图：裸路径
        val barePayload = """{"p":"/data/user/0/com.palmnote/files/images/c.jpg"}"""

        val got = LifeImageFiles.pathsIn(listOf(arrayPayload, underlayPayload, barePayload))

        assertEquals(
            setOf(
                "/data/user/0/com.palmnote/files/images/a.jpg",
                "/data/user/0/com.palmnote/files/images/b.png",
                "/data/user/0/com.palmnote/files/images/c.jpg"
            ),
            got
        )
    }

    /**
     * 分隔符两种都要认：真机是 Linux 正斜杠，Robolectric 在 Windows 宿主上给反斜杠。
     *
     * 反斜杠用 [Char] 码拼出来，不在源码里写字面转义序列——那条路径既容易被编辑器/工具链
     * 二次转义，也会让这条断言的意图变得难读。
     */
    @Test
    fun `pathsIn 同时支持正反斜杠分隔符`() {
        val bs = Char(92).toString()
        val sep = bs
        val windowsPath = listOf("C:", "Users", "x", "files", "images", "a.jpg").joinToString(sep)
        val linuxPath = "/data/user/0/com.palmnote/files/images/b.jpg"

        val windowsPayload = "{\"p\":\"$windowsPath\"}"
        val linuxPayload = "{\"p\":\"$linuxPath\"}"

        assertEquals(
            setOf(windowsPath, linuxPath),
            LifeImageFiles.pathsIn(listOf(windowsPayload, linuxPayload))
        )
    }

    @Test
    fun `pathsIn 不会把非 images 目录的路径当成图片`() {
        val payload = """{"note":"hello","other":"/data/user/0/com.palmnote/files/attachments/x.jpg"}"""
        assertTrue(LifeImageFiles.pathsIn(listOf(payload)).isEmpty())
    }

    @Test
    fun `deleteAll 只删 images 目录内的文件`() {
        val filesDir = tmp.newFolder("files")
        val images = File(filesDir, "images").apply { mkdirs() }
        val inside = File(images, "photo.jpg").apply { writeText("x") }
        val outside = File(filesDir, "outside.jpg").apply { writeText("x") }

        LifeImageFiles.deleteAll(
            setOf(inside.absolutePath, outside.absolutePath, "/etc/hosts"),
            filesDir
        )

        assertFalse("images 内的文件应被删除", inside.exists())
        assertTrue("images 外的文件必须保留（防越界误删）", outside.exists())
    }

    @Test
    fun `deleteAll 对空集合与不存在路径静默无操作`() {
        val filesDir = tmp.newFolder("empty")
        LifeImageFiles.deleteAll(emptySet(), filesDir)
        LifeImageFiles.deleteAll(setOf("/data/user/0/com.palmnote/files/images/gone.jpg"), filesDir)
    }
}
