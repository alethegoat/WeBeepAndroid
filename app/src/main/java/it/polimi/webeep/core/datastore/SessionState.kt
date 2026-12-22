package it.polimi.webeep.core.datastore

/**
 * What the persisted session allows. Derived from the stored token and user id, never persisted itself.
 * The user id outlives a rejected token because it is what ties the data on disk to its owner.
 */
enum class SessionState {
    /** A token is stored. */
    ACTIVE,

    /** The token was rejected, but the owner of the local data is still known. */
    EXPIRED,

    /** Neither a token nor a user id: any local data has no owner. */
    LOGGED_OUT
}
