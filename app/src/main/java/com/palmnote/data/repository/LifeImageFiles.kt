package com.palmnote.data.repository

import com.palmnote.domain.util.AppLogger
import java.io.File

/**
 * 回收**复制进 `filesDir/images`** 的记录图片（`LifePhoto.persistUriToImages` 的产物）。
 *
 * 为什么需要它：相册选择器给的是一次性 `content://` 授权，选图时已把字节复制成实文件；
 * 改成实文件后必须配套回收，否则删记录 / 删模板 / 清空回收站都不会释放空间——
 * 图片只增不减（此前 `content://` 不占 App 空间，迁移后变成新的泄漏源）。
 *
 * **只在不可恢复的路径调用**：
 * - `deleteTemplateCascade`（模板硬删，记录不可恢复）
 * - `hardDeleteRecycled`（回收站彻底删除）
 * 进回收站（`delete`）时**不能**删：用户恢复记录后图片还要用。
 *
 * 路径形态：IMAGE 字段 `{"p":"/…/files/images/x.jpg"}`、旧单图裸路径、MAP 底图 `underlay`。
 * 用正则扫 `fieldsData` 里 `/files/images/` 前缀，三种形态一并覆盖。
 */
internal object LifeImageFiles {

    /**
     * 从**路径开头**捕获完整绝对路径。
     *
     * 两点都必须做到：
     * ① **不能只捕获 `/files/images/…` 片段**：`File(片段)` 不是合法绝对路径、也不落在
     * `filesDir/images` 下，边界检查会全部跳过——回收等于没做（首版踩过）；
     * ② **分隔符两种都要认**：真机是 Linux 正斜杠，但 Robolectric 在 Windows 宿主上给出
     * 反斜杠路径，只认 `/` 会让本地测试与 CI 结论相反（测试首次失败就栽在这）。
     *
     * 排除集含 `\` `"` 空白 `,` `}` `]`：JSON 未转义时以 `"` 收尾，转义嵌套
     * （IMAGE 数组存成字符串）时以 `\"` 收尾，两种都不能把收尾符吞进路径。
     */
    private val PATH = Regex(
        """(?:[A-Za-z]:[/\\]|/)[^"\s,}\]]*files[/\\]images[/\\][^"\\\s,}\]]+"""
    )

    fun pathsIn(fieldsJsonList: Iterable<String>): Set<String> =
        fieldsJsonList.flatMapTo(mutableSetOf()) { raw ->
            PATH.findAll(raw).map { it.value }.toList()
        }

    /**
     * 删除 [paths] 中确属 `filesDir/images` 下、且文件存在的项。
     *
     * 边界：只认 canonicalFile 的父目录等于 images 根——脏数据里的相对路径 / 越界路径
     * （如 `../../` 逃逸）一律跳过，避免误删文件。
     */
    fun deleteAll(paths: Set<String>, filesDir: File) {
        if (paths.isEmpty()) return
        val root = runCatching { File(filesDir, "images").canonicalFile }.getOrNull() ?: return
        paths.forEach { path ->
            runCatching {
                val file = File(path).canonicalFile
                if (file.parentFile == root && file.exists() && file.delete()) {
                    AppLogger.d("LifeImageFiles", "reclaimed ${file.name}")
                }
            }
        }
    }
}
