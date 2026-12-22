package it.polimi.webeep.feature.download.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Stateful entry of the storage screen. */
@Composable
fun StorageRoute(onBackClick: () -> Unit, modifier: Modifier = Modifier, viewModel: StorageViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    StorageScreen(state = state, onAction = viewModel::onAction, onBackClick = onBackClick, modifier = modifier)
}
