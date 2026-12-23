package it.polimi.webeep.feature.fileviewer.presentation

import androidx.annotation.StringRes
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.WeBeepSnackbarVisuals
import it.polimi.webeep.core.ui.util.ObserveEffects
import it.polimi.webeep.core.ui.util.canOpenWithExternalApp
import it.polimi.webeep.core.ui.util.openWithExternalApp
import it.polimi.webeep.core.ui.util.shareFile
import kotlinx.coroutines.launch

/** Stateful entry of the viewer: performs share and open-with effects and says when they cannot be done. */
@Composable
fun FileViewerRoute(onBackClick: () -> Unit, modifier: Modifier = Modifier, viewModel: FileViewerViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val shareChooserTitle = stringResource(R.string.file_viewer_share_chooser)
    val openWithChooserTitle = stringResource(R.string.file_viewer_open_with)

    val resources = LocalResources.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    // Launched apart: showing a message suspends, and must not hold back the next effect.
    fun showMessage(@StringRes messageRes: Int) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(WeBeepSnackbarVisuals(resources.getString(messageRes)))
        }
    }

    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is FileViewerEffect.Share ->
                if (!shareFile(context, effect.file, effect.mimeType, effect.title, shareChooserTitle)) {
                    showMessage(R.string.file_viewer_share_failed)
                }
            is FileViewerEffect.OpenExternally -> {
                // The chooser opens empty rather than failing when no app fits, so that is checked first.
                val opened = canOpenWithExternalApp(context, effect.file, effect.mimeType, effect.title) &&
                    openWithExternalApp(context, effect.file, effect.mimeType, effect.title, openWithChooserTitle)
                if (!opened) showMessage(R.string.file_viewer_no_app)
            }
            is FileViewerEffect.ShowMessage -> showMessage(effect.messageRes)
        }
    }

    FileViewerScreen(
        state = state,
        mediaCallFactory = rememberMediaCallFactory(),
        onAction = viewModel::onAction,
        onBackClick = onBackClick,
        modifier = modifier,
        snackbarHostState = snackbarHostState
    )
}
