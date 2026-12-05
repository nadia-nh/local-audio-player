package com.example.audioplayer.domain

/**
 * Where a queue should start once the missing (null) entries are dropped from it: at the entry
 * that was at [startIndex], or if that one is missing, at the next, or else the last.
 */
fun startIndexWithoutNulls(queue: List<Any?>, startIndex: Int): Int {
    val lastIndex = queue.count { it != null } - 1
    return queue.take(startIndex).count { it != null }.coerceAtMost(lastIndex).coerceAtLeast(0)
}
