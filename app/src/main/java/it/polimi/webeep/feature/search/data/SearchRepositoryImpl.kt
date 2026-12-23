package it.polimi.webeep.feature.search.data

import it.polimi.webeep.core.database.dao.LocatedModule
import it.polimi.webeep.core.database.dao.SearchDao
import it.polimi.webeep.core.database.entity.ModuleContentEntity
import it.polimi.webeep.core.di.DefaultDispatcher
import it.polimi.webeep.core.network.MoodleFileUrlBuilder.stripAuthFromUrl
import it.polimi.webeep.feature.course.domain.model.FileResource
import it.polimi.webeep.feature.course.domain.model.ModuleType
import it.polimi.webeep.feature.search.domain.SearchRepository
import it.polimi.webeep.feature.search.domain.model.SearchEntry
import it.polimi.webeep.feature.search.domain.model.SearchTarget
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn

/** [SearchRepository] over the contents that Room holds for the course screen. */
class SearchRepositoryImpl @Inject constructor(
    private val searchDao: SearchDao,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher
) : SearchRepository {

    // Room runs both again at every write, whatever it changed. Between the two answers a file can be without its module: it is
    // left out until the other one arrives.
    override fun observeEntries(): Flow<List<SearchEntry>> = combine(
        searchDao.observeModules().distinctUntilChanged(),
        searchDao.observeFiles().distinctUntilChanged()
    ) { modules, files ->
        val filesByModule = files.groupBy { it.moduleId }
        modules.flatMap { it.toEntries(filesByModule[it.id].orEmpty()) }
    }.flowOn(defaultDispatcher)

    override fun observeMissingCourses(): Flow<Int> = searchDao.observeNeverFetchedCount().distinctUntilChanged()

    /** What the course screen shows for the module: one row, one per file, or a folder with its files. */
    private fun LocatedModule.toEntries(files: List<ModuleContentEntity>): List<SearchEntry> = when {
        // An empty folder has its own page in place of the files.
        modName == ModuleType.FOLDER ->
            listOf(toEntry(SearchTarget.Folder)) + files.filter { it.fileUrl != url }.map { toFileEntry(it) }
        modName in ModuleType.Link -> url.ifUsable { listOf(toEntry(SearchTarget.Link(it))) }
        modName in ModuleType.Activity -> url.ifUsable { listOf(toEntry(SearchTarget.Activity(modName, it))) }
        // The row has the name of the module, but the one of the file is what the user remembers from a download.
        files.size == 1 -> {
            val file = files.first()
            listOf(toEntry(SearchTarget.File(file.toDomain()), alias = file.filename.takeIf { it != name }))
        }
        else -> files.map { toFileEntry(it) }
    }

    private fun LocatedModule.toEntry(target: SearchTarget, alias: String? = null) =
        SearchEntry(id = "module:$id", courseId = courseId, title = name, alias = alias, place = sectionName, target = target)

    private fun LocatedModule.toFileEntry(file: ModuleContentEntity) = SearchEntry(
        id = "file:${file.id}",
        courseId = courseId,
        title = file.filename,
        // A module that is not a folder has no row of its own here: its files answer to its name.
        alias = name.takeIf { modName != ModuleType.FOLDER },
        place = name,
        target = SearchTarget.File(file.toDomain())
    )

    private fun String?.ifUsable(entries: (String) -> List<SearchEntry>): List<SearchEntry> =
        if (isNullOrBlank()) emptyList() else entries(stripAuthFromUrl(this))

    private fun ModuleContentEntity.toDomain() = FileResource(
        filename = filename,
        filepath = filepath ?: "/",
        fileUrl = stripAuthFromUrl(fileUrl),
        fileSize = fileSize ?: 0L,
        mimeType = mimeType,
        timeModified = timeModified
    )
}
