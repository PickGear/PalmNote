package com.palmnote.ui.life

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/**
 * 相册字段（IMAGE）的载荷（总纲 §3.7(2) 相册升级）：每张照片一个路径 + 可选标题。
 *
 * **载荷三种形态都认，零迁移**（沿用原类型名，只换 fieldsData 里的 JSON 内容）：
 * - 旧单图：裸路径字符串（`/data/.../a.jpg` 或 `content://...`）；
 * - 旧数组：字符串数组（历史多图尝试的遗留）；
 * - 新载荷：对象数组 `[{"p":路径,"t":标题}]`。
 *
 * 序列化统一写成对象数组；标题为空时省略 `t`，让新载荷尽量短。
 */
data class LifePhoto(val path: String, val title: String = "")

private val photosJson = Json { ignoreUnknownKeys = true }

internal fun parsePhotos(raw: String?): List<LifePhoto> {
    if (raw.isNullOrBlank()) return emptyList()
    val parsed = runCatching {
        when (val el = photosJson.parseToJsonElement(raw)) {
            is JsonArray -> el.mapNotNull { item ->
                when (item) {
                    is JsonPrimitive -> item.contentOrNull?.takeIf { it.isNotBlank() }?.let { LifePhoto(it) }
                    is JsonObject -> (item["p"] as? JsonPrimitive)?.contentOrNull
                        ?.takeIf { it.isNotBlank() }
                        ?.let { p -> LifePhoto(p, (item["t"] as? JsonPrimitive)?.contentOrNull.orEmpty()) }
                    else -> null
                }
            }
            // 裸路径（旧单图）不是合法 JSON 数组时走到这里，原样当一张
            else -> listOf(LifePhoto(raw))
        }
    }.getOrNull()
    // JSON 解析失败 = 裸路径，按单张兜底；绝不静默丢图
    return parsed ?: listOf(LifePhoto(raw))
}

internal fun serializePhotos(photos: List<LifePhoto>): String = buildJsonArray {
    photos.forEach { photo ->
        add(buildJsonObject {
            put("p", photo.path)
            if (photo.title.isNotBlank()) put("t", photo.title)
        })
    }
}.toString()

/**
 * 把相册选择器返回的 `content://` URI **复制进 `filesDir/images`**，返回持久文件路径。
 *
 * 为什么必须复制：`PickVisualMedia` 的授权是一次性的——不申请
 * `takePersistableUriPermission` 的话，进程重启 / 跨进程（小组件）后 URI 即失效，
 * 照片与地图底图会整体加载失败且界面无任何提示（数据还在、图没了）。
 * 同类先例：备份恢复与小组件背景图都申请了持久授权，但逐 URI 申请在多选场景
 * 会被系统截断，且 URI 仍指向媒体库（用户在相册删原图后依然失效）——复制是唯一稳妥解。
 *
 * 返回 `null` = 读取失败（权限被撤 / 文件被删），调用方应放弃这张图而不是存坏路径。
 */
internal suspend fun persistUriToImages(context: Context, uri: Uri): String? =
    withContext(Dispatchers.IO) {
        runCatching {
            val dir = java.io.File(context.filesDir, "images").apply { mkdirs() }
            val ext = context.contentResolver.getType(uri)
                ?.substringAfterLast('/', "jpg")?.take(5) ?: "jpg"
            // 文件名由源 URI 派生：同一张图重复选择命中同一文件（不再产生两份），
            // 也消除了「同毫秒选 9 张 + 千分之一随机」的撞名覆盖风险。
            val stem = "life_${uri.toString().hashCode().toUInt().toString(16)}"
            val out = java.io.File(dir, "$stem.$ext")
            if (out.exists() && out.length() > 0L) return@runCatching out.absolutePath
            context.contentResolver.openInputStream(uri)?.use { input ->
                out.outputStream().use { input.copyTo(it) }
            } ?: return@runCatching null
            out.absolutePath
        }.getOrNull()
    }
