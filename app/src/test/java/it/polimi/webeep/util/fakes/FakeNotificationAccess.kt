package it.polimi.webeep.util.fakes

import it.polimi.webeep.feature.sync.domain.NotificationAccess

class FakeNotificationAccess(var enabled: Boolean = true) : NotificationAccess {
    override fun isEnabled(): Boolean = enabled
}
