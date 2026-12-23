# 0009. Download a course only when it may have changed

Status: Accepted

## Context

Every background check downloaded the full contents of every course and rewrote them in Room, although most of them had not changed: data, battery and disk spent for nothing.

Moodle offers `core_course_get_updates_since`, which lists the activities of a course with something newer than a given time. It does not see everything: an activity that a date restriction has just opened, deletions, moves, renamed sections, and activity types that do not implement the check (reported as `missingcallback`). The course's `cacherev` is only given to teachers.

## Decision

- A background check asks that function about each course, filtered to `configuration` and `fileareas`, so that the student's own views, grades and comments do not count. It downloads the course only when something is listed, a warning other than `missingcallback` is returned or the call fails.
- The time asked about is the start of the last full fetch, by the device's clock, less 1 hour for differences with the server's.
- Every course is still downloaded in full every 12 hours. That bounds how late anything the function cannot report is noticed, while a course costs at most two downloads a day instead of one per check. "Check now" uses 1 hour.
- Opening or refreshing a course always downloads it. The server would then report nothing older than that download, so the worker also downloads a course whose cached files differ from its snapshot: a file first seen in the app is still notified.
- Without the function, every check is a full one, as before.
- The times live in `course_sync_meta` (database version 8), not in `SyncState`, whose format is fixed.

## Consequences

- An unchanged course costs one small request instead of its whole content. The number of requests is the same.
- A file made available by a date restriction, or in an activity the function cannot see, can be notified up to 12 hours late.
- A device clock more than 1 hour ahead of the server's can hide a change until the next full fetch.
- Finished courses are checked weekly, and opening the app within 30 minutes of a check does not check again.
