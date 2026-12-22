package it.polimi.webeep.util.fakes

import it.polimi.webeep.feature.sync.domain.SyncNotifications

class FakeSyncNotifications : SyncNotifications {
    var expiredNotifyCount = 0
    var expiredCancelCount = 0

    override fun createChannel() = Unit
    override suspend fun deliverPending() = Unit
    override fun notifySessionExpired() {
        expiredNotifyCount++
    }
    override fun cancelSessionExpired() {
        expiredCancelCount++
    }
    override fun cancelAll() = Unit
}
