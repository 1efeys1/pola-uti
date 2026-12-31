package com.polauti.app.engine

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object InkMapCacheStore {
    fun write(file: File, inkMap: InkMap) {
        file.parentFile?.mkdirs()
        DataOutputStream(BufferedOutputStream(FileOutputStream(file))).use { out ->
            out.writeInt(inkMap.width)
            out.writeInt(inkMap.height)
            out.write(inkMap.inkU8)
        }
    }

    fun read(file: File): InkMap? {
        if (!file.exists()) return null
        return runCatching {
            DataInputStream(BufferedInputStream(FileInputStream(file))).use { input ->
                val width = input.readInt()
                val height = input.readInt()
                val size = width * height
                if (width <= 0 || height <= 0 || size <= 0 || size > 64_000_000) {
                    return null
                }
                val bytes = ByteArray(size)
                input.readFully(bytes)
                InkMap(width, height, bytes)
            }
        }.getOrNull()
    }
}
