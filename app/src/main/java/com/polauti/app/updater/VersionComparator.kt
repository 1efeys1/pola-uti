package com.polauti.app.updater

object VersionComparator {
    fun isRemoteNewer(currentVersion: String, remoteTag: String): Boolean {
        val current = parseVersion(currentVersion) ?: return false
        val remote = parseVersion(remoteTag) ?: return false
        val maxLen = maxOf(current.size, remote.size)
        for (i in 0 until maxLen) {
            val c = current.getOrElse(i) { 0 }
            val r = remote.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun parseVersion(raw: String): List<Int>? {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        if (cleaned.isEmpty()) return null
        val parts = cleaned.split('.')
        val numbers = parts.map { it.toIntOrNull() ?: return null }
        return if (numbers.isEmpty()) null else numbers
    }
}
