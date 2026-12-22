package it.polimi.webeep.core.ui.util

import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.ui.components.StateIllustration
import org.junit.Assert.assertEquals
import org.junit.Test

class DataErrorIllustrationsTest {

    @Test
    fun `a missing connection and an expired session have their own drawing`() {
        val errors = listOf(
            DataError.Network,
            DataError.Unauthorized,
            DataError.Forbidden,
            DataError.Server("x"),
            DataError.Storage,
            DataError.Unknown
        )

        errors.forEach { error ->
            val expected = when (error) {
                DataError.Network -> StateIllustration.Offline
                DataError.Unauthorized -> StateIllustration.SessionExpired
                DataError.Forbidden, is DataError.Server, DataError.Storage, DataError.Unknown -> StateIllustration.Error
            }
            assertEquals(error.toString(), expected, errorIllustrationFor(error.toMessageRes()))
        }
    }
}
