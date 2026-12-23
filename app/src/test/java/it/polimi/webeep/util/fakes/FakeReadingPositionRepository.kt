package it.polimi.webeep.util.fakes

import it.polimi.webeep.feature.fileviewer.domain.ReadingPositionRepository

class FakeReadingPositionRepository : ReadingPositionRepository {
    /** Saved pages by URL. */
    val pages = mutableMapOf<String, Int>()

    override suspend fun lastPage(url: String): Int? = pages[url]

    override suspend fun save(url: String, page: Int) {
        if (page > 0) pages[url] = page else pages.remove(url)
    }

    override suspend fun clear() {
        pages.clear()
    }
}
