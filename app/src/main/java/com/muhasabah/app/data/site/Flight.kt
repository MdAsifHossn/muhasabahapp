package com.muhasabah.app.data.site

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Reader for the website's React Server Components ("flight") payload — what a Next.js page sends
 * when requested with the `RSC: 1` header. The app reads the same data the website's pages show,
 * without the website needing a separate API.
 *
 * Rows look like `id:JSON`, `id:I[module…,"ExportName"]` (client component) or `id:T<hexlen>,text`.
 */
class Flight private constructor(
    private val rows: Map<String, JsonElement>,
    private val texts: Map<String, String>,
    /** Row id → client component export name, e.g. "36" → "DailyForm". */
    val clientRefs: Map<String, String>,
    /** Every JS chunk the page's client components use (action ids are read from these). */
    val chunks: Set<String>,
) {
    private val resolved = HashMap<String, JsonElement>()

    fun row(id: String): JsonElement? {
        resolved[id]?.let { return it }
        texts[id]?.let { return JsonPrimitive(it) }
        val raw = rows[id] ?: return null
        resolved[id] = JsonNull // cycle guard
        return resolve(raw).also { resolved[id] = it }
    }

    /** The resolved root model (row 0). */
    val root: JsonElement get() = row("0") ?: JsonNull

    private fun resolve(e: JsonElement): JsonElement = when (e) {
        is JsonArray -> {
            // Element tuple: ["$", type, key, props, …] — keep "$L" client refs readable as "$C:Name".
            if (e.size >= 4 && (e[0] as? JsonPrimitive)?.contentOrNull == "$") {
                val type = (e[1] as? JsonPrimitive)?.contentOrNull
                val typeOut = if (type != null && type.startsWith("\$L") && clientRefs.containsKey(type.substring(2))) {
                    JsonPrimitive("\$C:" + clientRefs[type.substring(2)])
                } else resolve(e[1])
                JsonArray(listOf(e[0], typeOut, e[2], resolve(e[3])))
            } else JsonArray(e.map { resolve(it) })
        }
        is JsonObject -> JsonObject(e.mapValues { resolve(it.value) })
        is JsonPrimitive -> if (e.isString) resolveString(e.content) else e
    }

    private fun resolveString(s: String): JsonElement {
        if (!s.startsWith("$") || s.length < 2) return JsonPrimitive(s)
        val tag = s[1]
        return when {
            s == "\$undefined" -> JsonNull
            tag == '$' -> JsonPrimitive(s.substring(1))
            tag == 'D' -> JsonPrimitive(s.substring(2)) // Date → ISO string
            tag == 'n' -> JsonPrimitive(s.substring(2).toBigIntegerOrNull() ?: 0)
            tag == 'I' && s == "\$Infinity" -> JsonPrimitive(Double.POSITIVE_INFINITY)
            tag == 'L' || tag == '@' -> {
                val id = s.substring(2)
                clientRefs[id]?.let { JsonPrimitive("\$C:$it") } ?: path(id)
            }
            tag == 'Q' || tag == 'W' -> path(s.substring(2)) // Map / Set → their entries array
            tag.isLetterOrDigit() && tag.isHexDigit() -> path(s.substring(1))
            else -> JsonPrimitive(s)
        }
    }

    private fun path(ref: String): JsonElement {
        val parts = ref.split(':')
        var cur: JsonElement = row(parts[0]) ?: return JsonNull
        for (key in parts.drop(1)) {
            cur = when (cur) {
                is JsonObject -> cur[key] ?: JsonNull
                is JsonArray -> key.toIntOrNull()?.let { cur.getOrNull(it) } ?: JsonNull
                else -> JsonNull
            }
        }
        return cur
    }

    /** Props of every place the client component [name] is rendered, in page order. */
    fun propsOf(name: String): List<JsonObject> {
        val out = ArrayList<JsonObject>()
        walk(root) { el ->
            if (el.type == "\$C:$name") el.props?.let(out::add)
        }
        return out
    }

    fun firstProps(name: String): JsonObject? = propsOf(name).firstOrNull()

    companion object {
        private val json = Json { ignoreUnknownKeys = true; isLenient = true }

        fun parse(body: ByteArray): Flight {
            val rows = HashMap<String, JsonElement>()
            val texts = HashMap<String, String>()
            val refs = HashMap<String, String>()
            val chunks = LinkedHashSet<String>()
            var i = 0
            val n = body.size
            while (i < n) {
                // id
                val colon = indexOf(body, ':'.code.toByte(), i)
                if (colon < 0) break
                val id = String(body, i, colon - i, Charsets.UTF_8).trim()
                var p = colon + 1
                val tag = if (p < n) body[p].toInt().toChar() else ' '
                if (tag == 'T') {
                    val comma = indexOf(body, ','.code.toByte(), p)
                    val len = String(body, p + 1, comma - p - 1, Charsets.UTF_8).toInt(16)
                    texts[id] = String(body, comma + 1, len, Charsets.UTF_8)
                    i = comma + 1 + len
                    continue
                }
                val end = indexOf(body, '\n'.code.toByte(), p).let { if (it < 0) n else it }
                val line = String(body, p, end - p, Charsets.UTF_8)
                i = end + 1
                when {
                    line.startsWith("I[") -> runCatching {
                        val arr = json.parseToJsonElement(line.substring(1)) as JsonArray
                        (arr.getOrNull(2) as? JsonPrimitive)?.contentOrNull?.let { refs[id] = it }
                        (arr.getOrNull(1) as? JsonArray)?.forEach { c ->
                            (c as? JsonPrimitive)?.contentOrNull?.takeIf { it.endsWith(".js") }?.let(chunks::add)
                        }
                    }
                    line.startsWith("E") -> runCatching { rows[id] = kotlinx.serialization.json.buildJsonObject { put("__error", json.parseToJsonElement(line.substring(1))) } }
                    line.startsWith("HL") || line.startsWith("D") || line.startsWith("W") -> Unit
                    else -> runCatching { rows[id] = json.parseToJsonElement(line) }
                }
            }
            return Flight(rows, texts, refs, chunks)
        }

        private fun indexOf(b: ByteArray, v: Byte, from: Int): Int {
            for (k in from until b.size) if (b[k] == v) return k
            return -1
        }
    }
}

private fun Char.isHexDigit() = this in '0'..'9' || this in 'a'..'f'

/** A React element in the resolved tree. */
class FlightElement(val type: String?, val props: JsonObject?)

fun JsonElement.asElement(): FlightElement? {
    val a = this as? JsonArray ?: return null
    if (a.size < 4 || (a[0] as? JsonPrimitive)?.contentOrNull != "$") return null
    return FlightElement((a[1] as? JsonPrimitive)?.contentOrNull, a[3] as? JsonObject)
}

/** Depth-first walk over every element in [node]. */
fun walk(node: JsonElement, visit: (FlightElement) -> Unit) {
    when (node) {
        is JsonArray -> {
            val el = node.asElement()
            if (el != null) {
                visit(el)
                el.props?.values?.forEach { walk(it, visit) }
            } else node.forEach { walk(it, visit) }
        }
        is JsonObject -> node.values.forEach { walk(it, visit) }
        else -> Unit
    }
}

/** All visible text inside [node], in order (server-rendered parts of a page). */
fun textOf(node: JsonElement?): String {
    if (node == null) return ""
    val sb = StringBuilder()
    fun go(n: JsonElement) {
        when (n) {
            is JsonPrimitive -> if (n.isString) {
                val s = n.content
                if (!s.startsWith("\$C:")) sb.append(s)
            } else if (n !is JsonNull) sb.append(n.content)
            is JsonArray -> {
                val el = n.asElement()
                if (el != null) {
                    el.props?.get("children")?.let { go(it) }
                } else n.forEach { go(it) }
            }
            else -> Unit
        }
    }
    go(node)
    return sb.toString()
}

/**
 * Every visible text leaf in [node], in document order (icons/SVG skipped). Server-rendered parts of
 * a page are read from this list, e.g. `texts.after("টানা জমা")` → "১৩ দিন".
 */
fun textLeaves(node: JsonElement?): List<String> {
    val out = ArrayList<String>()
    fun go(n: JsonElement) {
        when (n) {
            is JsonPrimitive -> if (n !is JsonNull) {
                val s = n.content.trim()
                if (s.isNotEmpty() && !s.startsWith("\$C:")) out += s
            }
            is JsonArray -> {
                val el = n.asElement()
                if (el != null) {
                    if (el.type == "svg" || el.type == "script" || el.type == "style") return
                    el.props?.get("children")?.let { go(it) }
                } else n.forEach { go(it) }
            }
            else -> Unit
        }
    }
    if (node != null) go(node)
    return out
}

/** The text right after [label] (a label/value pair in server markup). */
fun List<String>.after(label: String): String? {
    val i = indexOfFirst { it == label }
    return if (i >= 0) getOrNull(i + 1) else null
}

/** Elements matching [predicate] anywhere under [node]. */
fun findElements(node: JsonElement, predicate: (FlightElement) -> Boolean): List<FlightElement> {
    val out = ArrayList<FlightElement>()
    walk(node) { if (predicate(it)) out += it }
    return out
}

val FlightElement.className: String get() = (props?.get("className") as? JsonPrimitive)?.contentOrNull.orEmpty()
val FlightElement.href: String? get() = (props?.get("href") as? JsonPrimitive)?.contentOrNull
val FlightElement.children: JsonElement? get() = props?.get("children")
