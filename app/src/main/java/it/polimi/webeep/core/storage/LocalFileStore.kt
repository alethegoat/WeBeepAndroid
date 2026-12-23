package it.polimi.webeep.core.storage

import java.io.File

/**
 * A directory of app-private files. Shared by downloads and the viewer cache so both write through `.part` files and
 * replace atomically. Only the viewer cache has a size budget: what the user downloaded is never removed to make room.
 *
 * Does no locking of its own: callers serialize operations on the same file.
 *
 * @property directory Root of the store; every file handed out stays inside it (see [containedFile]).
 */
class LocalFileStore(val directory: File, private val maxBytes: Long = Long.MAX_VALUE) {

    /** Creates [directory] if needed. */
    fun ensureDirectory() {
        if (!directory.exists()) {
            directory.mkdirs()
        }
    }

    /**
     * Defense in depth against path traversal: callers sanitize names already, but the
     * resolved file must still stay inside [directory]. Null otherwise.
     */
    fun containedFile(safeName: String): File? = try {
        val dirCanonical = directory.canonicalPath
        val file = File(directory, safeName)
        val fileCanonical = file.canonicalPath
        if (fileCanonical == dirCanonical || fileCanonical.startsWith("$dirCanonical${File.separator}")) {
            file
        } else {
            null
        }
    } catch (_: Exception) {
        null
    }

    /** Scratch file next to [target]; data is written here so a failure never damages the old copy. */
    fun partFileFor(target: File): File = File(target.parentFile, "${target.name}$PART_SUFFIX")

    /** Replaces [target] with the finished [part]. */
    fun commit(part: File, target: File) {
        if (target.exists()) {
            target.delete()
        }
        if (!part.renameTo(target)) {
            part.copyTo(target, overwrite = true)
            part.delete()
        }
    }

    /** Marks [file] as just used, which makes it the last one [evict] would delete. */
    fun touch(file: File) {
        file.setLastModified(System.currentTimeMillis())
    }

    /**
     * Deletes the unfinished files nothing has written to for a day, which is what a killed process leaves behind. A
     * running transfer keeps its file recent. Only for stores whose transfers are not resumed later.
     */
    fun deleteStaleParts() {
        val oldest = System.currentTimeMillis() - STALE_PART_MILLIS
        directory.listFiles().orEmpty()
            .filter { isUnfinished(it) && it.lastModified() < oldest }
            .forEach { it.delete() }
    }

    /**
     * Deletes the oldest files until the directory fits the budget; never touches [keep], unfinished parts or their
     * validators. Returns the deleted files.
     */
    fun evict(keep: File? = null): List<File> {
        val files = directory.listFiles() ?: return emptyList()
        var total = files.sumOf { it.length() }
        if (total <= maxBytes) return emptyList()
        val deleted = mutableListOf<File>()
        files
            .filter { it != keep && !isUnfinished(it) }
            .sortedBy { it.lastModified() }
            .forEach { file ->
                if (total <= maxBytes) return deleted
                val size = file.length()
                if (file.delete()) {
                    total -= size
                    deleted += file
                }
            }
        return deleted
    }

    /** Whether [file] belongs to a transfer that is not finished: a partial file or the validator next to it. */
    fun isUnfinished(file: File): Boolean = file.name.endsWith(PART_SUFFIX) || file.name.endsWith(ETAG_SUFFIX)

    /** Names of the files that sit next to a finished one. */
    companion object {
        private const val PART_SUFFIX = ".part"
        private const val STALE_PART_MILLIS = 24L * 60L * 60L * 1000L

        /** Suffix of the validator kept next to a partial file. */
        const val ETAG_SUFFIX = "$PART_SUFFIX.etag"
    }
}
