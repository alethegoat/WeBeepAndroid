# 0010. Sign in through an Auth Tab

Status: Accepted

## Context

The PoliMi server redirects the SSO to `moodlemobile://` whatever scheme the app asks for. The official Moodle app declares the same scheme, so Android may hand our token to it, or ask the user which app to open (audit SEC-05).

An Auth Tab (`androidx.browser.auth`) is a browser tab opened for a result: the browser gives the redirect to the app that opened it, without going through intent filters. Not every browser has it.

## Decision

- The sign-in page opens in an Auth Tab waiting for `moodlemobile` when the browser declares it, otherwise in a Custom Tab, otherwise in a plain browser. The browser is the same in all three cases, so cookies and the hand-off to other apps do not change.
- The `moodlemobile` intent filter and `MainActivity.consumeSsoDeepLink` stay as they are. They serve browsers without Auth Tab and a redirect that lands outside the tab, such as after the CIE ID app.
- The result of the tab goes through `SsoCallbackRelay`, like the deep link. The relay hands over one answer per sign-in attempt, so the two roads cannot validate twice.
- It is not known whether the CIE ID app opens from an Auth Tab. After a tab closed without an answer, the login screen offers to open the page in a Custom Tab, as before.

## Consequences

- Where the Auth Tab is used, no other app receives the answer. Elsewhere the accepted risk of the custom scheme remains.
- An answer that arrives twice is validated once, unless the first validation failed.
- The Auth Tab lives in the app's own task, and `MainActivity` is `singleTask`: opening the app from its icon while the tab is open closes the tab. Someone who approved the sign-in in another app and came back that way has to start again, and is offered the browser, whose tab has a task of its own. Coming back from the recent apps keeps the tab.
- CIE ID and SPID have to be tried on a real device before a release, in the tab and through "open in the browser".
