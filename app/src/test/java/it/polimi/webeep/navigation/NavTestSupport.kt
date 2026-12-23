package it.polimi.webeep.navigation

import androidx.lifecycle.ViewModelStore
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.navigation.testing.TestNavHostController
import androidx.test.core.app.ApplicationProvider

internal object NavTestSupport {
    /**
     * Builds a [TestNavHostController] with the app's destinations (empty content) and [start] as start destination. The saved
     * state of its entries needs a [viewModelStore].
     */
    fun <T : Any> newController(start: T, viewModelStore: ViewModelStore? = null): TestNavHostController {
        val controller = TestNavHostController(ApplicationProvider.getApplicationContext())
        viewModelStore?.let(controller::setViewModelStore)
        controller.navigatorProvider.addNavigator(ComposeNavigator())
        controller.graph = controller.createGraph(startDestination = start) {
            composable<Login> {}
            composable<Dashboard> {}
            composable<Settings> {}
            composable<Storage> {}
            composable<CourseNews> {}
            composable<Deadlines> {}
            composable<Search> {}
            composable<CourseDetail> {}
            composable<FileViewer> {}
        }
        return controller
    }
}
