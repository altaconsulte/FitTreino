package com.example

import androidx.core.content.FileProvider

/** O FileProvider guarda as pastas em memória, mas cada teste do Robolectric usa pastas novas. */
fun forgetFileProviderPaths() {
    val cache = FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }.get(null) as MutableMap<*, *>
    synchronized(cache) { cache.clear() }
}
