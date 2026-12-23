package it.polimi.webeep.feature.dashboard.presentation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationPermissionTest {

    @Test
    fun `a permission already refused twice is refused without asking`() {
        assertTrue(refusedWithoutAsking(granted = false, explainBefore = false, explainAfter = false))
    }

    @Test
    fun `an answer given in the dialog is respected`() {
        // First refusal, second refusal, consent.
        assertFalse(refusedWithoutAsking(granted = false, explainBefore = false, explainAfter = true))
        assertFalse(refusedWithoutAsking(granted = false, explainBefore = true, explainAfter = false))
        assertFalse(refusedWithoutAsking(granted = true, explainBefore = false, explainAfter = false))
    }
}
