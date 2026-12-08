/**
 * Update checker: fetches the latest GitHub release and compares semver tags.
 */

package com.nevkythera.neva.util

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

object AppUpdater {
    const val REPOSITORY = "Nevkythera/Neva"
    private val versionPattern = Regex("v?(\\d+)\\.(\\d+)\\.(\\d+)")

    data class Release(
        val version: String,
        val notes: String,
        val url: String,
        val size: Long,
        val sha256: String?,
    )

    fun versionName(context: Context): String = try {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    } catch (_: Exception) {
        ""
    }

    fun versionCode(context: Context): Long = try {
        @Suppress("DEPRECATION")
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    } catch (_: Exception) {
        0L
    }

    fun isNewer(remote: String, current: String): Boolean {
        fun parse(v: String) = versionPattern.find(v)?.groupValues?.drop(1)?.map { it.toLongOrNull() ?: return null }
        val a = parse(remote) ?: return false
        val b = parse(current) ?: return false
        return a.zip(b).firstOrNull { it.first != it.second }?.let { it.first > it.second } ?: false
    }

    fun parseRelease(raw: String, current: String): Release? {
        val root = JSONObject(raw)
        if (root.optBoolean("draft") || root.optBoolean("prerelease")) return null
        val tag = root.getString("tag_name")
        if (!isNewer(tag, current)) return null
        val assets = root.getJSONArray("assets")
        val asset = (0 until assets.length()).map { assets.getJSONObject(it) }
            .firstOrNull { it.optString("name").endsWith(".apk", ignoreCase = true) }
            ?: error("新版本尚未上传 APK 安装包")
        val url = asset.getString("browser_download_url")
        check(url.startsWith("https://github.com/$REPOSITORY/releases/download/")) { "更新地址不属于项目仓库" }
        val digest = asset.optString("digest").removePrefix("sha256:").lowercase()
        val sha256 = if (Regex("[0-9a-f]{64}").matches(digest)) digest else null
        val size = asset.getLong("size")
        check(size in 1..100L * 1024 * 1024) { "更新包大小异常" }
        return Release(tag.removePrefix("v"), root.optString("body").ifBlank { "此版本未提供更新说明" }, url, size, sha256)
    }

    fun latest(current: String): Release? {
        val conn = connection("https://api.github.com/repos/$REPOSITORY/releases/latest")
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        return try {
            val code = conn.responseCode
            check(code == 200) { if (code == 404) "更新源暂无正式版本" else "检测更新失败：HTTP $code" }
            parseRelease(conn.inputStream.bufferedReader().use { it.readText() }, current)
        } finally {
            conn.disconnect()
        }
    }

    fun download(
        release: Release,
        target: File,
        onProgress: (Long) -> Unit,
        checkActive: () -> Unit,
    ): File {
        val part = File(target.parentFile, target.name + ".part")
        target.parentFile?.mkdirs()
        val conn = connection(release.url)
        try {
            check(conn.responseCode == 200) { "下载失败：HTTP ${conn.responseCode}" }
            val hash = MessageDigest.getInstance("SHA-256")
            var count = 0L
            conn.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var next = 0L
                    while (true) {
                        checkActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        count += read
                        check(count <= release.size) { "安装包大小与发布信息不符" }
                        hash.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                        if (count >= next) {
                            onProgress(count)
                            next = count + 64 * 1024
                        }
                    }
                }
            }
            check(count == release.size) { "安装包下载不完整，请重试" }
            if (release.sha256 != null) {
                check(hash.digest().joinToString("") { "%02x".format(it) } == release.sha256) { "安装包校验失败，请重试" }
            }
            java.nio.file.Files.move(part.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            onProgress(count)
            return target
        } finally {
            conn.disconnect()
            part.delete()
        }
    }

    fun updateApkFile(context: Context): File {
        val dir = File(context.cacheDir, "apks").apply { if (!exists()) mkdirs() }
        return File(dir, "neva-update.apk")
    }

    private fun connection(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            useCaches = false
            setRequestProperty("User-Agent", "Neva-Updater")
        }
}
