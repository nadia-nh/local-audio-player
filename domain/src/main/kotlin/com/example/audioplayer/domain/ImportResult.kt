package com.example.audioplayer.domain

/** How far an import has got: [done] of [total] files looked at. */
data class ImportProgress(val done: Int, val total: Int)

/** What an import did with the files it was given. */
data class ImportResult(
    /** Files that were not in the library and now are. */
    val added: Int = 0,
    /** Files that were already in the library, by URI or by name and size. */
    val alreadyThere: Int = 0,
    /** Files that could not be used: playlists, files that cannot be opened, or no access. */
    val skipped: Int = 0,
    /** True if the import stopped on an error, so the counts above may be short. */
    val failed: Boolean = false,
) {
    val isEmpty: Boolean get() = !failed && added == 0 && alreadyThere == 0 && skipped == 0
}
