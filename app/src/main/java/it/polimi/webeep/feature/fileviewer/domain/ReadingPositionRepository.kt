package it.polimi.webeep.feature.fileviewer.domain

/** The page each PDF was last read at, kept on the device. Pages are zero-based indices. */
interface ReadingPositionRepository {
    /** The page saved for the file at [url]; null when there is none. Never throws for unreadable data. */
    suspend fun lastPage(url: String): Int?

    /** Remembers [page] for the file at [url]; the first page (0) forgets the file, as that is where it opens anyway. */
    suspend fun save(url: String, page: Int)

    /** Forgets every position. */
    suspend fun clear()
}
