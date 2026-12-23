package it.polimi.webeep.feature.download.presentation

import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import it.polimi.webeep.core.ui.util.NavScreen
import it.polimi.webeep.navigation.Storage

/** Registers the storage destination; back is dropped unless the entry is resumed. */
fun NavGraphBuilder.storageDestination(onBack: () -> Unit) {
    composable<Storage> {
        NavScreen {
            StorageRoute(onBackClick = dropUnlessResumed(block = onBack))
        }
    }
}
