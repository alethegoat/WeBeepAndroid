package it.polimi.webeep.core.ui.util

import it.polimi.webeep.R
import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.RefreshState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RefreshProblemTest {

    private val serverFailure = RefreshState.Failed(DataError.Server("x"))

    @Test
    fun `without a connection the screen says offline, whatever the last refresh`() {
        listOf(RefreshState.Running, RefreshState.Done, RefreshState.Offline, serverFailure).forEach {
            assertEquals(RefreshProblem.Offline, refreshProblemOf(it, isOnline = false))
        }
        assertEquals(RefreshProblem.Offline, refreshProblemOf(RefreshState.Offline, isOnline = true))
    }

    @Test
    fun `online only a failure is worth saying`() {
        assertNull(refreshProblemOf(RefreshState.Running, isOnline = true))
        assertNull(refreshProblemOf(RefreshState.Done, isOnline = true))
        assertEquals(RefreshProblem.Failed(R.string.error_data_server), refreshProblemOf(serverFailure, isOnline = true))
    }

    @Test
    fun `an expired session is left to its banner`() {
        assertNull(refreshProblemOf(RefreshState.Failed(DataError.Unauthorized), isOnline = true))
    }
}
