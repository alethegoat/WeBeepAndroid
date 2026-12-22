# 0007. Keep the data when the session expires

Status: Accepted

## Context

A token rejected by WeBeep, for example because it was revoked or expired, used to wipe everything on the device. A previous audit (`docs/AUDIT-2026-09.md`, SEC-04) asked for this to protect users who share a device. The cost was that a student lost their cached courses and downloads, often without network at hand, although nobody else had touched the phone.

## Decision

The session has three states, derived from the secure store and never persisted on their own:

| State | Stored | Meaning |
|---|---|---|
| `ACTIVE` | token | Normal use. |
| `EXPIRED` | user id, no token | The token was rejected. Cached content stays readable and a banner offers to sign in. |
| `LOGGED_OUT` | neither | The local data has no owner. |

Local data is erased only:

- on explicit logout;
- when a different user signs in, before the new session is saved (an unknown previous user counts as different);
- when it is orphaned, that is, in `LOGGED_OUT`.

A rejected token removes the token only. Pending SSO passports are kept, because a login may be in progress.

## Consequences

- Revoking the token from the website no longer erases the device. Someone who has the unlocked phone can still read what was cached.
- The data stays in app-private storage, excluded from backup as before.
- The user id is what ties the data to its owner, so it is written only for the current token.
- Background sync stops while the session is expired and says so with one notification.
