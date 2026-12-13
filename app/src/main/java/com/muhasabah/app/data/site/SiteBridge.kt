package com.muhasabah.app.data.site

import android.util.Log
import com.muhasabah.app.data.ApiException
import com.muhasabah.app.data.SITE
import java.io.IOException
import java.net.URLDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.CacheControl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody

/** Thrown when the website sends the app to its login page (session ended). */
class LoggedOutException : Exception("লগইন করা নেই")

/**
 * Talks to the website the same way its own pages do: reads a page's server data (`RSC: 1`) and
 * calls its server actions (`Next-Action`). Action ids change on every website deploy, so they are
 * looked up by function name from the site's public JS files and refreshed when the site changes.
 */
class SiteBridge(private val client: OkHttpClient) {
    private val mutex = Mutex()
    private val actionIds = HashMap<String, String>()
    private val scannedChunks = HashSet<String>()
    /** Where found action ids are kept between app starts (set by the Application), so the first save
     *  after opening the app does not download the page and its JS files again. */
    var idsFile: java.io.File? = null
    private var idsLoaded = false

    /** Call with [mutex] held. */
    private fun loadIds() {
        if (idsLoaded) return
        idsLoaded = true
        runCatching {
            idsFile?.takeIf { it.exists() }?.readLines()?.forEach { line ->
                val i = line.indexOf('=')
                if (i > 0) actionIds.putIfAbsent(line.substring(0, i), line.substring(i + 1))
            }
        }
    }

    /** Call with [mutex] held. */
    private fun saveIds() {
        runCatching { idsFile?.writeText(actionIds.entries.joinToString("\n") { "${it.key}=${it.value}" }) }
    }
    /** Last copy of each page (set by the Application); lets screens show something at once. */
    var store: PageStore? = null
    /** Action-id scanning runs here, off the page load: the JS files are only needed to call actions. */
    private val background = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)

    /** Reads [path] (e.g. "/dashboard/amalnama?day=yesterday") as flight data. */
    /** Called with the site-wide theme id whenever a page carries it (root ThemeProvider / settings MyTheme). */
    var onSiteTheme: ((String) -> Unit)? = null

    suspend fun page(path: String): Flight = withContext(Dispatchers.IO) {
        if (coroutineContext[CacheOnlyKey] != null) {
            val saved = store?.read(path) ?: throw NotCached()
            return@withContext Flight.parse(saved)
        }
        val request = Request.Builder()
            .url(SITE + path)
            .header("RSC", "1")
            .cacheControl(CacheControl.FORCE_NETWORK)
            .build()
        val flight = try {
            client.newBuilder().followRedirects(false).build().newCall(request).execute().use { r ->
                val location = r.header("location").orEmpty()
                if (r.code in 300..399 && "/login" in location) throw LoggedOutException()
                if (r.code == 401) throw LoggedOutException()
                if (r.code in 300..399) throw ApiException("পাতাটি পাওয়া যায়নি", code = r.code)
                if (!r.isSuccessful) throw ApiException("সার্ভার থেকে তথ্য পাওয়া যায়নি (${r.code})", code = r.code)
                val bytes = r.body.bytes()
                Flight.parse(bytes).also { if (!it.redirectsToLogin()) store?.write(path, bytes) }
            }
        } catch (e: IOException) {
            throw ApiException("ইন্টারনেট সংযোগ নেই", offline = true)
        }
        // A redirect to /login inside the payload (server-side `redirect()`).
        if (flight.redirectsToLogin()) throw LoggedOutException()
        background.launch { registerChunks(flight.chunks) }
        runCatching {
            (flight.firstProps("ThemeProvider")?.str("siteTheme") ?: flight.firstProps("MyTheme")?.str("siteTheme"))
                ?.takeIf { it.isNotBlank() }?.let { onSiteTheme?.invoke(it) }
        }
        flight
    }

    private val prefetched = HashSet<String>()

    /** Loads [paths] in the background once per app run, so those screens open from a fresh saved copy. */
    fun prefetch(vararg paths: String) {
        val todo = synchronized(prefetched) { paths.filter { prefetched.add(it) } }
        for (p in todo) background.launch { runCatching { page(p) } }
    }

    /** Reads the page's JS files (all at once) for action ids. */
    private suspend fun registerChunks(chunks: Collection<String>) = kotlinx.coroutines.coroutineScope {
        val fresh = mutex.withLock { chunks.filter { it !in scannedChunks } }
        fresh.map { chunk ->
            async(Dispatchers.IO) {
                val js = runCatching {
                    client.newCall(Request.Builder().url(SITE + chunk).build()).execute().use { if (it.isSuccessful) it.body.string() else "" }
                }.getOrDefault("")
                mutex.withLock {
                    REF.findAll(js).forEach { m -> actionIds[m.groupValues[2]] = m.groupValues[1] }
                    if (js.isNotEmpty()) scannedChunks += chunk
                }
            }
        }.awaitAll()
        if (fresh.isNotEmpty()) mutex.withLock { loadIds(); saveIds() }
        Unit
    }

    /** Loads [pagePath] and waits until its JS files are scanned. */
    private suspend fun scanPage(pagePath: String) {
        registerChunks(page(pagePath).chunks)
    }

    /**
     * Calls the website server action [name] from the page at [pagePath] (the page whose client
     * code uses it). [args] are plain values or a [Form]. Returns the action's return value.
     */
    suspend fun action(name: String, pagePath: String, vararg args: Any?): JsonElement {
        // Never run an action while a screen only peeks at saved pages.
        if (kotlin.coroutines.coroutineContext[CacheOnlyKey] != null) throw NotCached()
        var id = mutex.withLock { loadIds(); actionIds[name] }
        if (id == null) {
            scanPage(pagePath) // loads that page's chunks → ids
            id = mutex.withLock { actionIds[name] } ?: throw ApiException("এই কাজটি এখন করা যাচ্ছে না (অ্যাকশন পাওয়া যায়নি)।")
        }
        val result = call(id, pagePath, args)
        if (result != null) return result
        // Stale id after a website deploy: rescan the page's chunks once and retry.
        mutex.withLock { actionIds.remove(name); scannedChunks.clear(); saveIds() }
        scanPage(pagePath)
        val retryId = mutex.withLock { actionIds[name] } ?: throw ApiException("এই কাজটি এখন করা যাচ্ছে না।")
        return call(retryId, pagePath, args) ?: throw ApiException("এই কাজটি এখন করা যাচ্ছে না।")
    }

    /** null = the server did not know this action id. */
    private suspend fun call(id: String, pagePath: String, args: Array<out Any?>): JsonElement? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(SITE + pagePath)
            .header("Next-Action", id)
            .header("Accept", "text/x-component")
            .header("Origin", SITE)
            .post(encode(args))
            .build()
        try {
            client.newBuilder().followRedirects(false).build().newCall(request).execute().use { r ->
                val bytes = r.body.bytes()
                val text = String(bytes, Charsets.UTF_8)
                if (r.code == 404 && (text.contains("Server action not found", true) || text.isBlank())) return@withContext null
                if (r.header("x-action-redirect")?.contains("/login") == true) throw LoggedOutException()
                val flight = runCatching { Flight.parse(bytes) }.getOrNull()
                val value = (flight?.root as? JsonObject)?.get("a") ?: JsonNull
                errorMessage(value)?.let { throw ApiException(it, code = r.code) }
                if (!r.isSuccessful) {
                    Log.w("SiteBridge", "action ${r.code}: ${text.take(300)}")
                    throw ApiException(if (r.code == 403) "এই কাজের অনুমতি নেই।" else "কাজটি সম্পন্ন হয়নি, আবার চেষ্টা করুন।", code = r.code)
                }
                value
            }
        } catch (e: IOException) {
            throw ApiException("ইন্টারনেট সংযোগ নেই", offline = true)
        }
    }

    private fun errorMessage(value: JsonElement): String? {
        val err = (value as? JsonObject)?.get("__error") as? JsonObject ?: return null
        val digest = err["digest"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val parts = digest.split(';')
        if (parts.size >= 3) runCatching { return URLDecoder.decode(parts[2], "UTF-8") }
        return "কাজটি সম্পন্ন হয়নি, আবার চেষ্টা করুন।"
    }

    /** React `encodeReply`: JSON array of args, or multipart when a FormData is among them. */
    private fun encode(args: Array<out Any?>): RequestBody {
        val forms = ArrayList<Form>()
        val model = JsonArray(args.map { arg ->
            when (arg) {
                is Form -> { forms += arg; JsonPrimitive("\$K" + forms.size.toString(16)) }
                else -> toJson(arg)
            }
        }).toString()
        if (forms.isEmpty()) return model.toRequestBody("text/plain;charset=UTF-8".toMediaType())
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
        forms.forEachIndexed { index, form ->
            form.fields.forEach { (k, v) -> body.addFormDataPart("_${index + 1}_$k", v) }
        }
        body.addFormDataPart("0", model)
        return body.build()
    }

    private fun toJson(v: Any?): JsonElement = when (v) {
        null -> JsonPrimitive("\$undefined")
        is JsonElement -> v
        is String -> JsonPrimitive(if (v.startsWith("$")) "$$v" else v)
        is Number -> JsonPrimitive(v)
        is Boolean -> JsonPrimitive(v)
        is Map<*, *> -> JsonObject(v.entries.associate { it.key.toString() to toJson(it.value) })
        is List<*> -> JsonArray(v.map { toJson(it) })
        else -> JsonPrimitive(v.toString())
    }

    companion object {
        private val REF = Regex("createServerReference\\)\\(\"([0-9a-f]{20,})\",[^\"]*?\"(\\w+)\"\\)")
    }
}

/** An HTML-form-like argument for actions that take `FormData`. Repeated keys are allowed. */
class Form {
    val fields = ArrayList<Pair<String, String>>()
    fun add(key: String, value: Any?) = apply { if (value != null) fields += key to value.toString() }
}

fun form(vararg pairs: Pair<String, Any?>) = Form().apply { pairs.forEach { add(it.first, it.second) } }

/** Server-side `redirect("/login")` shows up as a NEXT_REDIRECT error row. */
private fun Flight.redirectsToLogin(): Boolean {
    var found = false
    fun scan(e: JsonElement) {
        if (found) return
        when (e) {
            is JsonObject -> {
                val digest = (e["__error"] as? JsonObject)?.get("digest")?.jsonPrimitive?.contentOrNull
                if (digest != null && digest.startsWith("NEXT_REDIRECT") && "/login" in digest) found = true
            }
            else -> Unit
        }
    }
    // Error rows are only reachable through the tree; scan the root and its children shallowly.
    walkJson(root) { scan(it) }
    return found
}

private fun walkJson(e: JsonElement, visit: (JsonElement) -> Unit) {
    visit(e)
    when (e) {
        is JsonArray -> e.forEach { walkJson(it, visit) }
        is JsonObject -> e.values.forEach { walkJson(it, visit) }
        else -> Unit
    }
}
