package it.polimi.webeep.feature.dashboard.presentation

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.polimi.webeep.core.ui.util.ObserveEffects

/**
 * Stateful entry of the dashboard: wires the ViewModel to [DashboardScreen] and the two navigation callbacks, and asks for
 * the notification permission when the ViewModel says so.
 */
@Composable
fun DashboardRoute(
    onCourseClick: (courseId: Int) -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.onAction(DashboardAction.ScreenResumed)
    }
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            DashboardEffect.RequestNotificationPermission -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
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
        onSettingsClick = onSettingsClick,
        modifier = modifier
    )
}
