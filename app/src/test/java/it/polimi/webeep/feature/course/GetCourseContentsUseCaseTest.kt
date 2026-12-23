package it.polimi.webeep.feature.course

import app.cash.turbine.test
import it.polimi.webeep.core.common.CachedList
import it.polimi.webeep.core.common.ConnectivityObserver
import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.RefreshState
import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.feature.course.domain.CourseRepository
import it.polimi.webeep.feature.course.domain.GetCourseContentsUseCase
import it.polimi.webeep.feature.course.domain.model.CourseSummary
import it.polimi.webeep.feature.course.domain.model.FetchTimes
import it.polimi.webeep.feature.course.domain.model.Section
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GetCourseContentsUseCaseTest {

    private class FakeCourseRepository : CourseRepository {
        val cache = MutableStateFlow<List<Section>>(emptyList())
        var refreshResult: Resource<List<Section>> = Resource.Success(emptyList())
        val refreshedIds = mutableListOf<Int>()

        override suspend fun getCourseContents(courseId: Int): Resource<List<Section>> {
            refreshedIds += courseId
            return refreshResult
        }

        override fun getCachedCourseContents(courseId: Int): Flow<List<Section>> = cache

        override fun getLastSync(courseId: Int): Flow<Long?> = flowOf(null)

        override suspend fun getFetchTimes(courseId: Int): FetchTimes? = null

        override suspend fun hasChangedSince(courseId: Int, since: Long): Resource<Boolean> = Resource.Success(false)

        override suspend fun markUpToDate(courseId: Int, checkedAt: Long) = Unit

        override suspend fun getCourseSummary(courseId: Int): CourseSummary? = null
    }

    private val section = Section(id = 1, name = "Week 1", summary = null, sectionNumber = 1, modules = emptyList())
    private val repository = FakeCourseRepository()

    private fun online(value: Boolean) = object : ConnectivityObserver {
        override val isOnline: Flow<Boolean> = flowOf(value)
    }

    @Test
    fun `offline emits the cache and never refreshes`() = runTest {
        repository.cache.value = listOf(section)

        GetCourseContentsUseCase(repository, online(false))(5).test {
            assertEquals(CachedList(listOf(section), RefreshState.Running), awaitItem())
            assertEquals(CachedList(listOf(section), RefreshState.Offline), awaitItem())
            assertTrue(repository.refreshedIds.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `online refreshes the requested course`() = runTest {
        repository.cache.value = listOf(section)

        GetCourseContentsUseCase(repository, online(true))(5).test {
            awaitItem()
            assertEquals(RefreshState.Done, awaitItem().refresh)
            assertEquals(listOf(5), repository.refreshedIds)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an empty cache after a successful refresh is an empty list that is done`() = runTest {
        GetCourseContentsUseCase(repository, online(true))(5).test {
            awaitItem()
            assertEquals(CachedList(emptyList<Section>(), RefreshState.Done), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a refresh error is reported next to the cached content`() = runTest {
        repository.cache.value = listOf(section)
        repository.refreshResult = Resource.Error(DataError.Network)

        GetCourseContentsUseCase(repository, online(true))(5).test {
            awaitItem()
            assertEquals(CachedList(listOf(section), RefreshState.Failed(DataError.Network)), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
