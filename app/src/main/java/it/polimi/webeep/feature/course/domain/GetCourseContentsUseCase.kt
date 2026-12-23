package it.polimi.webeep.feature.course.domain

import it.polimi.webeep.core.common.CachedList
import it.polimi.webeep.core.common.ConnectivityObserver
import it.polimi.webeep.core.common.cacheThenRefresh
import it.polimi.webeep.feature.course.domain.model.Section
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/**
 * Loads the course sections tree: cache first, then network when online.
 */
class GetCourseContentsUseCase @Inject constructor(
    private val repository: CourseRepository,
    private val connectivityObserver: ConnectivityObserver
) {
    /** Emits the cached sections first, then the refreshed ones, each time with the state of the refresh; see [cacheThenRefresh]. */
    operator fun invoke(courseId: Int): Flow<CachedList<Section>> = cacheThenRefresh(
        cache = repository.getCachedCourseContents(courseId),
        connectivity = connectivityObserver,
        refresh = { repository.getCourseContents(courseId) }
    )
}
