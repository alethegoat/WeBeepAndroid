package it.polimi.webeep.feature.dashboard

import app.cash.turbine.test
import it.polimi.webeep.core.common.ConnectivityObserver
import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.RefreshState
import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.feature.dashboard.domain.GetCoursesUseCase
import it.polimi.webeep.feature.dashboard.domain.model.Course
import it.polimi.webeep.util.fakes.FakeDashboardRepository
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GetCoursesUseCaseTest {

    private val sampleCourse = Course(
        id = 1,
        shortname = "CS101",
        fullname = "Intro",
        summary = null,
        courseImage = null,
        progress = null,
        isFavourite = false,
        category = null,
        startDate = 0L,
        endDate = 0L
    )

    @Test
    fun `skips network sync when offline and emits cache`() = runTest {
        val repository = FakeDashboardRepository()
        repository.cachedCoursesFlow.value = listOf(sampleCourse)
        repository.syncResult = Resource.Success(emptyList())

        GetCoursesUseCase(repository, connectivity(false))().test {
            assertEquals(1, awaitItem().items.size)
            assertEquals(RefreshState.Offline, awaitItem().refresh)
            assertFalse(repository.syncCalled)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `syncs when online`() = runTest {
        val repository = FakeDashboardRepository()
        repository.cachedCoursesFlow.value = listOf(sampleCourse)
        repository.syncResult = Resource.Success(listOf(sampleCourse))

        GetCoursesUseCase(repository, connectivity(true))().test {
            awaitItem()
            assertTrue(repository.syncCalled)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a failed sync is reported as a typed error`() = runTest {
        val repository = FakeDashboardRepository()
        repository.syncResult = Resource.Error(DataError.Network, IOException("Unable to resolve host"))

        GetCoursesUseCase(repository, connectivity(true))().test {
            assertEquals(RefreshState.Running, awaitItem().refresh)
            assertEquals(RefreshState.Failed(DataError.Network), awaitItem().refresh)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun connectivity(online: Boolean) = object : ConnectivityObserver {
        override val isOnline: Flow<Boolean> = flowOf(online)
    }
}
