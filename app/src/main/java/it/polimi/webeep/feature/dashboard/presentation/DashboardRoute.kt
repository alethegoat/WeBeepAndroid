package it.polimi.webeep.feature.dashboard.presentation

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.app.ActivityCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.polimi.webeep.core.ui.util.ObserveEffects
import it.polimi.webeep.core.ui.util.openNotificationSettings

/**
 * Stateful entry of the dashboard: wires the ViewModel to [DashboardScreen] and the two navigation callbacks, and asks for
 * the notification permission when the ViewModel says so. If Android no longer shows its dialog, opens the settings instead.
 */
@Composable
fun DashboardRoute(
    onCourseClick: (courseId: Int) -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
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
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            DashboardEffect.RequestNotificationPermission -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                explainBefore = activity?.advisesExplanation() == true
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

private fun Activity.advisesExplanation(): Boolean =
    ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.POST_NOTIFICATIONS)
