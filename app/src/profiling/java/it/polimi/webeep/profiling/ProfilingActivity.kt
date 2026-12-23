@file:OptIn(ExperimentalSharedTransitionApi::class)

package it.polimi.webeep.profiling

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import it.polimi.webeep.core.ui.theme.WeBeepTheme
import it.polimi.webeep.core.ui.util.LocalNavAnimatedVisibilityScope
import it.polimi.webeep.core.ui.util.LocalNavSharedTransitionScope
import it.polimi.webeep.core.ui.util.NavScreen
import it.polimi.webeep.feature.course.presentation.CourseDetailScreen
import it.polimi.webeep.feature.course.presentation.CourseDetailUiState
import it.polimi.webeep.feature.dashboard.presentation.DashboardScreen
import it.polimi.webeep.navigation.CourseDetail
import it.polimi.webeep.navigation.Dashboard
import it.polimi.webeep.navigation.NavTransitions
import kotlinx.coroutines.delay

/** About what the app takes to read a course from the database: the contents land while the screen is still moving. */
private const val CONTENT_DELAY_MS = 60L

/**
 * The dashboard and a course with invented data, for the baseline profile and the benchmarks: the real ones are behind a
 * sign-in that a test cannot complete. It shows the app's own screens with the app's own transition between them.
 */
class ProfilingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WeBeepTheme {
                ProfilingGraph()
            }
        }
    }
}

@Composable
private fun ProfilingGraph() {
    val navController = rememberNavController()
    val transitions = remember { NavTransitions(reduceMotion = false) }
    SharedTransitionLayout(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
        CompositionLocalProvider(LocalNavSharedTransitionScope provides this) {
            NavHost(
                navController = navController,
                startDestination = Dashboard,
                enterTransition = { transitions.enter(initialState.destination, targetState.destination, pop = false) },
                exitTransition = { transitions.exit(initialState.destination, targetState.destination, pop = false) },
                popEnterTransition = { transitions.enter(initialState.destination, targetState.destination, pop = true) },
                popExitTransition = { transitions.exit(initialState.destination, targetState.destination, pop = true) }
            ) {
                composable<Dashboard> {
                    NavScreen {
                        DashboardScreen(
                            state = profilingDashboardState,
                            onAction = {},
                            onCourseClick = { navController.navigate(CourseDetail(it)) },
                            onNewsClick = {},
                            onDeadlinesClick = {},
                            onSearchClick = {},
                            onSettingsClick = {}
                        )
                    }
                }
                composable<CourseDetail> { entry ->
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                        val courseId = entry.toRoute<CourseDetail>().courseId
                        val state by produceState(CourseDetailUiState(courseId = courseId), courseId) {
                            delay(CONTENT_DELAY_MS)
                            value = profilingCourseState(courseId)
                        }
                        CourseDetailScreen(
                            state = state,
                            onAction = {},
                            onBackClick = { navController.navigateUp() }
                        )
                    }
                }
            }
        }
    }
}
