package com.muhasabah.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.io.File
import kotlin.concurrent.thread
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Debug-only helper: `adb shell am broadcast -n com.muhasabah.app/.ProbeReceiver --es url /path
 * [--es method POST --es body ... --es type text/plain --es headers "K: V|K: V" --es out name]`
 * runs the request with the app's cookies and writes the reply to files/probe/<out>.
 */
class ProbeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as MuhasabahApplication
        val pending = goAsync()
        thread {
            val out = File(context.filesDir, "probe").apply { mkdirs() }.resolve(intent.getStringExtra("out") ?: "last.txt")
            try {
                val url = intent.getStringExtra("url")!!.let { if (it.startsWith("/")) "https://amalnama.vercel.app$it" else it }
                val method = intent.getStringExtra("method") ?: "GET"
                val body = intent.getStringExtra("body")?.toRequestBody((intent.getStringExtra("type") ?: "text/plain;charset=UTF-8").toMediaType())
                val builder = Request.Builder().url(url).method(method, if (method == "GET") null else body ?: "".toRequestBody())
                intent.getStringExtra("headers")?.split('|')?.filter { ':' in it }?.forEach {
                    builder.header(it.substringBefore(':').trim(), it.substringAfter(':').trim())
                }
                app.http.newBuilder().followRedirects(false).build().newCall(builder.build()).execute().use { r ->
                    out.writeText("STATUS ${r.code}\n" + r.headers.joinToString("\n") { "${it.first}: ${it.second}" }.replace(Regex("(?im)^set-cookie:.*$"), "set-cookie: <hidden>") + "\n\n" + r.body.string())
                }
            } catch (e: Exception) {
                out.writeText("ERROR $e")
            }
            pending.finish()
        }
    }
}
