package it.polimi.webeep.feature.dashboard.presentation

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.core.app.ActivityCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.polimi.webeep.core.ui.components.WeBeepSnackbarVisuals
import it.polimi.webeep.core.ui.util.ObserveEffects
import it.polimi.webeep.core.ui.util.openNotificationSettings
import kotlinx.coroutines.launch

/**
 * Stateful entry of the dashboard: wires the ViewModel to [DashboardScreen] and the navigation callbacks, and asks for
 * the notification permission when the ViewModel says so. If Android no longer shows its dialog, opens the settings instead.
 * [chosenCourseId] is the course open beside the list, if any.
 */
@Composable
fun DashboardRoute(
    onCourseClick: (courseId: Int) -> Unit,
    onNewsClick: () -> Unit,
    onDeadlinesClick: () -> Unit,
    onSearchClick: (query: String) -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
    chosenCourseId: Int? = null,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val activity = LocalActivity.current
    // Saved: the activity can be recreated while the system dialog is open.
    var explainBefore by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (activity != null && refusedWithoutAsking(granted, explainBefore, activity.advisesExplanation())) {
            openNotificationSettings(activity)
        }
        viewModel.onAction(DashboardAction.ScreenResumed)
    }
    val resources = LocalResources.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            DashboardEffect.RequestNotificationPermission -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                explainBefore = activity?.advisesExplanation() == true
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            // Launched apart: showing a message suspends, and must not hold back the next effect.
            is DashboardEffect.ShowError -> coroutineScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(WeBeepSnackbarVisuals(resources.getString(effect.messageRes)))
            }
        }
    }
    LifecycleResumeEffect(viewModel) {
        viewModel.onAction(DashboardAction.ScreenResumed)
        onPauseOrDispose {}
    }

    DashboardScreen(
        // The text field reads the synchronous query; everything else comes from the flow.
        state = state.copy(searchQuery = viewModel.searchQuery),
        onAction = viewModel::onAction,
        onCourseClick = onCourseClick,
        onNewsClick = onNewsClick,
        onDeadlinesClick = onDeadlinesClick,
        onSearchClick = onSearchClick,
        onSettingsClick = onSettingsClick,
        chosenCourseId = chosenCourseId,
        modifier = modifier,
        snackbarHostState = snackbarHostState
    )
}

private fun Activity.advisesExplanation(): Boolean =
    ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.POST_NOTIFICATIONS)
