package it.polimi.webeep.core.ui.util

import androidx.annotation.StringRes
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.StateIllustration

/**
 * Drawing for a failed load, for the screens that only know the message of the error.
 * A missing connection and an expired session have their own, because the way out of them is different.
 */
fun errorIllustrationFor(@StringRes messageRes: Int): StateIllustration = when (messageRes) {
    R.string.error_data_network -> StateIllustration.Offline
    R.string.error_session_expired -> StateIllustration.SessionExpired
    else -> StateIllustration.Error
}
