/**
 * Classifies a download URL and opens web pages in the browser.
 */

package com.nevkythera.neva.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object DownloadLinkResolver {

    sealed interface Kind {
        data object DirectApk : Kind
        data object Lanzou : Kind
        data object WebPage : Kind
        data object Empty : Kind
    }

    fun classify(url: String?): Kind {
        if (url.isNullOrBlank()) return Kind.Empty
        if (isLanzou(url)) return Kind.Lanzou
        val path = url.substringBefore('?').substringBefore('#')
        return if (path.endsWith(".apk", ignoreCase = true)) Kind.DirectApk else Kind.WebPage
    }

    fun isLanzou(url: String): Boolean {
        val host = Regex("^https?://([^/]+)", RegexOption.IGNORE_CASE)
            .find(url)?.groupValues?.get(1)?.lowercase()
            ?: return false
        return host.contains("lanzou") || host.contains("lanzo")
    }

    fun lanzouPwd(vararg texts: String?): String? {
        for (text in texts) {
            val t = text ?: continue
            val m = Regex("【\\s*密码\\s*[:：]\\s*([^】]+?)\\s*】").find(t)
                ?: Regex("密码\\s*[:：]\\s*([A-Za-z0-9]{2,12})").find(t)
            if (m != null && m.groupValues[1].isNotBlank()) return m.groupValues[1].trim()
        }
        return null
    }

    fun openInBrowser(context: Context, url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
            } else {
                Toast.makeText(context, "没有可打开链接的应用", Toast.LENGTH_SHORT).show()
            }
        } catch (_: Throwable) {
            Toast.makeText(context, "无法打开链接", Toast.LENGTH_SHORT).show()
        }
    }
}
