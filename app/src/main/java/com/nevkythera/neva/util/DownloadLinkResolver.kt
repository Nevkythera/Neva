/**
 * Classifies a download URL as a direct APK or a web page and opens web pages in the browser.
 */

package com.nevkythera.neva.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object DownloadLinkResolver {

    sealed interface Kind {
        data object DirectApk : Kind
        data object WebPage : Kind
        data object Empty : Kind
    }

    fun classify(url: String?): Kind {
        if (url.isNullOrBlank()) return Kind.Empty
        val path = url.substringBefore('?').substringBefore('#')
        return if (path.endsWith(".apk", ignoreCase = true)) Kind.DirectApk else Kind.WebPage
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
