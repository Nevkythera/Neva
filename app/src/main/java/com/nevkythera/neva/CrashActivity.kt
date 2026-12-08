/**
 * Crash report screen running in the isolated :crash process. Uses plain Android views
 * (no Compose) so it can still render after the main process crashes. Offers copy-log and restart.
 */

package com.nevkythera.neva

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.nevkythera.neva.util.CrashHandler

class CrashActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashHandler.markCrashActivityRunning()

        val report = try {
            CrashHandler.readReport(this) ?: "无法读取崩溃报告"
        } catch (_: Throwable) {
            "无法读取崩溃报告"
        }

        setContentView(buildUi(report))
    }

    override fun onDestroy() {
        CrashHandler.markCrashActivityStopped()
        super.onDestroy()
    }

    private fun buildUi(report: String): View {
        val pad = dp(18)
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.BLACK)
            setPadding(pad, dp(28), pad, dp(28))
            isFillViewport = true
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        }

        box.addView(textView("应用崩溃", 19f, Color.WHITE, Typeface.BOLD))
        box.addView(space(dp(6)))
        box.addView(textView("捕获到一次未处理的异常：", 13f, Color.rgb(180, 180, 180)))
        box.addView(space(dp(12)))

        val stackView = TextView(this).apply {
            text = report
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.rgb(235, 235, 235))
            setTextIsSelectable(true)
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        }
        box.addView(stackView)
        box.addView(space(dp(18)))

        val copyBtn = Button(this).apply {
            text = "复制崩溃日志"
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
            setOnClickListener { copyLog(report) }
        }
        box.addView(copyBtn)
        box.addView(space(dp(10)))

        val restartBtn = Button(this).apply {
            text = "重新启动"
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
            setOnClickListener { restartApp() }
        }
        box.addView(restartBtn)

        scroll.addView(box)
        return scroll
    }

    private fun textView(text: String, sizeSp: Float, color: Int, style: Int = Typeface.NORMAL): TextView =
        TextView(this).apply {
            this.text = text
            textSize = sizeSp
            setTextColor(color)
            typeface = Typeface.create(Typeface.DEFAULT, style)
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        }

    private fun space(heightPx: Int): android.view.View = android.view.View(this).apply {
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun copyLog(text: String) {
        val ok = try {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Neva 崩溃日志", text))
            true
        } catch (_: Throwable) {
            false
        }
        Toast.makeText(
            this,
            if (ok) "崩溃日志已复制" else "复制失败，请长按日志手动选择",
            Toast.LENGTH_SHORT,
        ).show()
    }

    private fun restartApp() {
        try {
            CrashHandler.clearReport(this)
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            startActivity(intent)
            finish()
        } catch (_: Throwable) {
            finish()
        }
    }
}
