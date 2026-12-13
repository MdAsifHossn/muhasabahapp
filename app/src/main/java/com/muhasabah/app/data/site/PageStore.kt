package com.muhasabah.app.data.site

import android.util.LruCache
import java.io.File
import java.security.MessageDigest
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

/**
 * The last copy of every site page the app read (raw `RSC: 1` bytes), in memory and on disk, so a screen can show
 * it at once while the fresh copy loads (see [CacheOnly] and rememberLoader). Cleared on login / logout, because
 * the pages belong to the signed-in account.
 */
class PageStore(cacheDir: File) {
    private val dir = File(cacheDir, "rsc").apply { mkdirs() }
    private val memory = object : LruCache<String, ByteArray>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ByteArray) = value.size
    }

    private fun file(path: String): File {
        val hash = MessageDigest.getInstance("SHA-1").digest(path.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(dir, hash)
    }

    fun read(path: String): ByteArray? {
        memory.get(path)?.let { return it }
        val f = file(path)
        if (!f.exists()) return null
        return runCatching { f.readBytes() }.getOrNull()?.also { memory.put(path, it) }
    }

    fun write(path: String, bytes: ByteArray) {
        memory.put(path, bytes)
        runCatching {
            val tmp = File(dir, "tmp-" + System.nanoTime())
            tmp.writeBytes(bytes)
            tmp.renameTo(file(path))
        }
        trim()
    }

    fun clear() {
        memory.evictAll()
        dir.listFiles()?.forEach { it.delete() }
    }

    /** Keeps the disk copy under ~40 MB (oldest pages go first). */
    private fun trim() {
        val files = dir.listFiles() ?: return
        var total = files.sumOf { it.length() }
        if (total <= 40L * 1024 * 1024) return
        for (f in files.sortedBy { it.lastModified() }) {
            total -= f.length()
            f.delete()
            if (total <= 30L * 1024 * 1024) break
        }
    }
}

/** Coroutine marker: inside it, [SiteBridge.page] answers only from [PageStore] (throws [NotCached] otherwise). */
object CacheOnly : AbstractCoroutineContextElement(CacheOnlyKey)

/** Separate key object: an object cannot pass itself to its own constructor (it is still null there → crash). */
object CacheOnlyKey : CoroutineContext.Key<CacheOnly>

class NotCached : Exception("not cached")
