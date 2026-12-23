package it.polimi.webeep.core.session.data

import android.app.Application
import coil.Coil
import coil.annotation.ExperimentalCoilApi
import it.polimi.webeep.core.common.AppDirectories
import it.polimi.webeep.core.common.runCatchingCancellable
import it.polimi.webeep.core.di.IoDispatcher
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

/**
 * The HTTP, viewer and image caches, which hold what the user downloaded with the session. The HTTP and image caches are
 * emptied through their owners: deleting a directory under a live cache breaks its journal, and Coil also holds images in memory.
 */
class SessionCaches @Inject constructor(
    private val application: Application,
    private val okHttpClient: dagger.Lazy<OkHttpClient>,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    /** Empties every cache; one failing does not keep the others. */
    @OptIn(ExperimentalCoilApi::class)
    suspend fun clear() {
        withContext(ioDispatcher) {
            runCatchingCancellable { okHttpClient.get().cache?.evictAll() }
            runCatchingCancellable { File(application.cacheDir, AppDirectories.VIEWER_CACHE).deleteRecursively() }
            runCatchingCancellable { Coil.imageLoader(application).memoryCache?.clear() }
            runCatchingCancellable { Coil.imageLoader(application).diskCache?.clear() }
        }
    }
}
