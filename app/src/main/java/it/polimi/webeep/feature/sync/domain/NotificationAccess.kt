package it.polimi.webeep.feature.sync.domain

/** Whether the system lets the app show notifications. */
interface NotificationAccess {

    /** `false` when the permission is missing or the app's notifications are turned off. Read on each call: it changes outside the app. */
    fun isEnabled(): Boolean
}
