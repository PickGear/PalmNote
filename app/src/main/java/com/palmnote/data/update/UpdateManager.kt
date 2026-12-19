package com.palmnote.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.palmnote.app.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/** GitHub Release 信息（只取更新所需字段）。 */
data class UpdateRelease(
    val tag: String,
    val title: String,
    val notes: String,
    val htmlUrl: String,
    val apkUrl: String?,
    val apkName: String?,
    val checksumUrl: String?
)

/**
 * GitHub tag 常带 `v` 前缀，而文案里已写死「v%1$s」，展示前统一去掉，
 * 避免出现「发现新版本 vv1.4.4」这类重复前缀。
 */
fun displayTag(tag: String): String =
    tag.trim().removePrefix("v").removePrefix("V").ifBlank { tag.trim() }

sealed interface UpdateCheckResult {
    data class UpToDate(val release: UpdateRelease?) : UpdateCheckResult
    data class Available(val release: UpdateRelease) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

/**
 * GitHub 正式版检查 + App 内下载 APK + SHA-256 校验 + 拉起系统安装器覆盖安装。
 *
 * - 只查 GitHub 最新正式 Release（仓库 release workflow 只把不带 `-` 的正式 tag 发到 GitHub）；
 * - 下载后强制对比 `SHA256SUMS.txt`，校验失败不交给安装器；
 * - Android 不允许完全静默安装：仍需系统安装确认页用户点「更新」；首次还要开启
 *   「安装未知应用」权限（[openInstallPermissionSettings]）。
 */
@Singleton
class UpdateManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    companion object {
        const val REPO = "PickGear/PalmNote"
        private const val RELEASES_URL = "https://api.github.com/repos/$REPO/releases/latest"
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 20_000

        /**
         * 语义版本比较（忽略前导 v，beta 预发布低于同名正式版）：
         * `1.4.3 > 1.4.3-beta3`、`1.4.4 > 1.4.3-beta3`、`1.4.3-beta10 > 1.4.3-beta2`。
         */
        @Suppress("CyclomaticComplexMethod", "ReturnCount")
        fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
            val remote = parseVersion(remoteTag)
            val current = parseVersion(currentVersion)
            for (i in 0 until 3) {
                val r = remote.numbers.getOrElse(i) { 0 }
                val c = current.numbers.getOrElse(i) { 0 }
                if (r != c) return r > c
            }
            if (remote.pre == current.pre) return false
            if (remote.pre.isEmpty()) return true
            if (current.pre.isEmpty()) return false
            val size = maxOf(remote.pre.size, current.pre.size)
            for (i in 0 until size) {
                val a = remote.pre.getOrNull(i)
                val b = current.pre.getOrNull(i)
                if (a == b) continue
                if (a == null) return false
                if (b == null) return true
                val an = a.toIntOrNull()
                val bn = b.toIntOrNull()
                return when {
                    an != null && bn != null -> an > bn
                    an != null -> true
                    bn != null -> false
                    else -> a > b
                }
            }
            return false
        }

        private data class ParsedVersion(val numbers: List<Int>, val pre: List<String>)

        private fun parseVersion(raw: String): ParsedVersion {
            val cleaned = raw.trim().removePrefix("v").removePrefix("V")
            val main = cleaned.substringBefore("-").substringBefore("+")
            val numbers = main.split(".").map { it.toIntOrNull() ?: 0 }
            val prePart = cleaned.substringAfter("-", "").substringBefore("+")
            val pre = if (prePart.isBlank()) emptyList() else {
                // beta3 → ["beta", "3"]，方便数字段按数值比较（beta10 > beta2）
                Regex("\\d+|\\D+").findAll(prePart.lowercase()).map { it.value }.toList()
            }
            return ParsedVersion(numbers, pre)
        }
    }

    @Suppress("CyclomaticComplexMethod")
    suspend fun checkLatest(): UpdateCheckResult = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = openGitHub(RELEASES_URL)
            val code = conn.responseCode
            if (code != 200) {
                val message = when (code) {
                    403, 429 -> "请求过于频繁，请稍后再试"
                    404 -> "未找到发布页"
                    else -> "检查失败（HTTP $code）"
                }
                return@withContext UpdateCheckResult.Error(message)
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val release = parseRelease(JSONObject(body))
            if (release.tag.isBlank()) return@withContext UpdateCheckResult.Error("发布信息缺少版本号")
            if (isNewerVersion(release.tag, BuildConfig.VERSION_NAME)) {
                UpdateCheckResult.Available(release)
            } else {
                UpdateCheckResult.UpToDate(release)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            UpdateCheckResult.Error("检查失败：${e.message ?: "网络不可用"}")
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseRelease(json: JSONObject): UpdateRelease {
        val tag = json.optString("tag_name")
        val assets = json.optJSONArray("assets")
        var apkUrl: String? = null
        var apkName: String? = null
        var checksumUrl: String? = null
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                val url = asset.optString("browser_download_url")
                if (name.equals("SHA256SUMS.txt", ignoreCase = true)) checksumUrl = url
                if (name.endsWith(".apk", ignoreCase = true) && apkUrl == null) {
                    apkUrl = url
                    apkName = name.substringAfterLast('/')
                }
            }
        }
        return UpdateRelease(
            tag = tag,
            title = json.optString("name").ifBlank { tag },
            notes = json.optString("body"),
            htmlUrl = json.optString("html_url"),
            apkUrl = apkUrl,
            apkName = apkName,
            checksumUrl = checksumUrl
        )
    }

    /**
     * 下载最新 APK 并校验 SHA-256；成功返回应用私有 cache 里的文件。
     * 必须同时拿到 `SHA256SUMS.txt` 里对应 APK 的校验值，缺校验值直接失败。
     */
    @Suppress("CyclomaticComplexMethod", "LongMethod")
    suspend fun downloadApk(
        release: UpdateRelease,
        onProgress: (Float) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        val apkUrl = release.apkUrl
        val sumsUrl = release.checksumUrl
        val apkName = release.apkName
        if (apkUrl.isNullOrBlank() || apkName.isNullOrBlank()) {
            return@withContext Result.failure(IOException("该版本没有可下载的 APK"))
        }
        if (sumsUrl.isNullOrBlank()) {
            return@withContext Result.failure(IOException("缺少 SHA256SUMS.txt，请前往 GitHub 手动下载"))
        }
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val target = File(dir, apkName)
        val part = File(dir, "$apkName.part")
        var conn: HttpURLConnection? = null
        try {
            if (part.exists()) part.delete()
            conn = open(apkUrl)
            val code = conn.responseCode
            if (code != 200) throw IOException("下载失败（HTTP $code）")
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var downloaded = 0L
                    var lastReported = -1
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0) {
                            val percent = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                            if (percent != lastReported) {
                                lastReported = percent
                                onProgress(percent / 100f)
                            }
                        }
                    }
                }
            }
            val sums = fetchText(sumsUrl)
            val expected = sums.lineSequence()
                .map { it.trim() }
                .firstOrNull { it.endsWith(" $apkName") || it.endsWith(" *$apkName") || it.endsWith("  $apkName") }
                ?.substringBefore(' ')
                ?.lowercase()
                ?: throw IOException("校验文件缺少 $apkName 的校验项")
            val actual = sha256(part)
            if (actual != expected) {
                part.delete()
                throw IOException("APK 校验失败，请重试或前往 GitHub 手动下载")
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.delete()
                throw IOException("保存安装包失败")
            }
            onProgress(1f)
            Result.success(target)
        } catch (e: CancellationException) {
            part.delete()
            throw e
        } catch (e: Exception) {
            part.delete()
            Result.failure(IOException(e.message ?: "下载失败", e))
        } finally {
            conn?.disconnect()
        }
    }

    fun canInstallPackages(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    fun installApk(file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
        }
    }

    fun openReleasePage(url: String) {
        if (url.isBlank()) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    private fun openGitHub(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            requestMethod = "GET"
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "PalmNote/${BuildConfig.VERSION_NAME}")
        }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            requestMethod = "GET"
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "PalmNote/${BuildConfig.VERSION_NAME}")
        }

    private fun fetchText(url: String): String {
        var conn: HttpURLConnection? = null
        try {
            conn = open(url)
            val code = conn.responseCode
            if (code != 200) throw IOException("获取校验文件失败（HTTP $code）")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn?.disconnect()
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
