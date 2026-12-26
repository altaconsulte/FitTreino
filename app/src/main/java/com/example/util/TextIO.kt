package com.example.util

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

private const val MAX_BYTES = 5 * 1024 * 1024

/** Lê texto UTF-8 com teto de tamanho, para um arquivo errado (um vídeo, por exemplo) não esgotar a memória. */
fun InputStream.readTextLimited(maxBytes: Int = MAX_BYTES): String {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    while (true) {
        val read = read(buffer)
        if (read < 0) break
        if (out.size() + read > maxBytes) throw IOException("arquivo grande demais")
        out.write(buffer, 0, read)
    }
    return String(out.toByteArray(), Charsets.UTF_8)
}
