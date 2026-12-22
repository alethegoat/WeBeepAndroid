# 0008. Downloads as persistent, resumable work

Status: Accepted

## Context

A download lived in a coroutine of the repository. Closing the app lost it, a dropped connection started it over, there was no percentage and no way to cancel, and a file replaced by the teacher looked as if it had never been downloaded while the old copy stayed on disk.

## Decision

- Every download is a unique WorkManager work per Moodle file, with a network constraint and exponential backoff. A file is identified by its URL without token, query and Moodle's revision number.
- It is not expedited and runs no foreground service. A foreground service would need a permission, a notification and a declared type, to protect transfers that are usually seconds long. WorkManager's 10-minute limit is harmless when the next run can resume; a file that cannot be resumed is given up after 5 runs instead of being downloaded from zero for ever.
- A partial file is resumed with `Range` and `If-Range`. Moodle's PHP ignores `If-Range`, so the app also compares the `ETag` of a `206` with the stored one and checks where the range starts; on any mismatch it starts again. Without a strong `ETag` it never resumes, so two versions of a file are never joined.
- A Room table records what is on the device and which Moodle file it is, without a foreign key to the course tables.
- Because WorkManager stops workers asynchronously, a writer must still own its file for every step that creates, truncates or commits it.

## Consequences

- Downloads survive the process and wait for the network. An explicit tap uses any network; the Wi-Fi-only setting applies to background sync only.
- The work queue holds the token-free URL and name of each file; a session wipe cancels and prunes it.
- `DownloadWorker` cannot be renamed or moved, like `CourseSyncWorker`.
- The database is no longer only a cache: a destructive reset loses the record, which is rebuilt from the files where the cached courses allow it.
- At most 3 files transfer at once; the others show as queued.
- The app never deletes a finished download on its own; the user deletes them from the storage screen.
