# Local sync, sign-out and conflict policy

This document describes the behaviour implemented in `SyncWorker`, `SignOutCoordinator`,
`MigrationManager`, `SyncActions` and the Room layer for all seven synchronised modules:
tasks, goals, targets, milestones, plans, plan steps and notes.

## Ownership and separation

- Guest records use `ownerId = "guest"` and `ownerType = "guest"`. They stay on the device until
  the user explicitly confirms migration.
- Account records use `ownerId = <Firebase UID>` and `ownerType = "account"`.
- Guest data is never uploaded automatically.
- Pending-change counting and cache clearing are owner scoped. Sign-out never deletes guest rows or
  another UID's rows.
- Before clearing any cache, `SignOutCoordinator` rechecks `FirebaseAuth.getCurrentUser().getUid()`
  against the UID captured when sign-out started. If they differ, nothing is cleared.

## Sync states

Every module uses the same `SyncState` values:

| Status | Meaning |
| --- | --- |
| `LOCAL_ONLY` | Guest or preserved cloud copy; never uploaded automatically. |
| `PENDING_UPLOAD` | Account record created/edited locally and waiting to be pushed. |
| `PENDING_DELETE` | Account deletion staged for the cloud. |
| `SYNCED` | Room and Firestore agree; no known local edit. |

Settings shows an owner-scoped pending-change count, or an explicit guest-only message.

## Push and pull

Background sync runs on a connected network via WorkManager every 15 minutes, plus app-start and
explicit "sync now" requests. `SyncWorker` processes parents before children:

1. goals
2. plans
3. targets
4. milestones
5. tasks
6. plan steps
7. notes

Push behaviour:

- `PENDING_UPLOAD` records are written to `users/{uid}/{collection}/{id}` with `SetOptions.merge()`
  and then marked `SYNCED`.
- `PENDING_DELETE` records are deleted from Firestore and then removed from Room.
- Every child document now includes `uid` and `id` fields matching the authenticated owner path.
- Guest records are skipped.

Pull behaviour:

- Missing local records are inserted as `SYNCED`.
- A newer cloud version of a `SYNCED` record replaces the local row.
- A newer cloud version of a pending record creates a conflict copy.
- A locally `LOCAL_ONLY` cloud copy is never overwritten by later cloud updates; it is a preserved
  conflict snapshot and is not uploaded.

## Conflict strategy

**Pending local changes win.** A pending local edit is never silently overwritten.

When both sides changed:

1. The local row is left untouched and keeps its pending state.
2. The cloud row is inserted with a new UUID and a `" (cloud copy <timestamp>)"` title suffix.
3. It is marked `LOCAL_ONLY` so it cannot overwrite the account record.
4. The cloud timestamp is acknowledged so the same copy is not recreated on every sync.
5. A type-namespaced mapping (`type:id -> copyId`) is recorded for the rest of that sync run.
6. Cloud-owned descendants (`SYNCED` or previous conflict-copy `LOCAL_ONLY` rows) are moved to the
   conflict-copy parent and marked `LOCAL_ONLY`.
7. Locally pending descendants stay attached to the pending local parent.
8. Later cloud records have their relationship fields remapped through the mapping, so a child is
   never attached to an incorrect or pending parent because its parent was copied.

Examples of remapped relationships:

- Goal copy: tasks, plans, targets, milestones and notes referencing the original goal.
- Plan copy: tasks, plan steps and notes referencing the original plan.
- Task copy: plan steps and notes referencing the original task.
- Target copy: tasks referencing the original target.
- Step copy: tasks referencing the original plan step.

The user sees both versions and can manually merge, rename or delete the copy.

## Sign-out safety

`SignOutCoordinator` runs for Dashboard, Settings and migration cancellation:

1. Count pending uploads/deletes for the captured UID only.
2. If none exist, clear reminders and the UID-owned Room cache, sign out and return to Welcome.
3. If any exist, warn with the pending count and offer:
   - **Sync now, then sign out** — enqueue `SyncWorker`, observe WorkManager completion, recheck
     the owner-scoped pending count, then sign out only when it is zero.
   - **Discard** — requires a second explicit confirmation before clearing data.
   - **Cancel** — stay signed in with all data intact.
4. If sync remains incomplete, retry is offered only while the bounded attempt budget remains.
   Otherwise only explicit discard or cancel is available.
5. No silent cache clearing occurs. No observer outlives the activity; `observeForever` is removed
   in `onDestroy`.
6. Migration cancellation marks that UID as cancelled in `MigrationManager`, so an in-flight
   transaction cannot relabel guest records after sign-out. Cancelling the sign-out warning resumes
   migration.

## Retry and error handling

- `SyncRetryRules` bounds WorkManager retries to five run attempts. After that, `SyncWorker` returns
  failure and the periodic worker may try again on a later schedule.
- Offline writes remain `PENDING_UPLOAD` or `PENDING_DELETE` locally; no data is lost and Settings
  reports the pending count.
- Guest migration uses one Firestore transaction and changes local ownership only after the
  transaction succeeds.
- Migration cancellation prevents the post-transaction local relabelling race.

## Firestore security

`firestore.rules` is prepared for deployment with `firebase.json`:

- Reads and writes require `request.auth.uid == uid` in `users/{uid}`.
- Profile writes require a `uid` field equal to the path UID.
- Every child write requires both `id == docId` and `uid == uid`.
- Legacy child documents missing `uid` can be updated once; they cannot be reassigned to a different
  UID.
- Guest data is never written to Firestore except by the explicit migration path, which uses the
  authenticated UID in every document.

The rules are **not deployed** by this repository change.

## Exact Firebase deployment and verification

From the `ToDoApp` directory, with Firebase CLI installed and the correct Firebase project:

```bash
npm install -g firebase-tools
firebase login
firebase use --add          # select the project that owns app/google-services.json
firebase deploy --only firestore:rules
```

Verify in the Firebase console:

1. Open **Firestore Database -> Rules** and confirm the deployed text matches `firestore.rules`.
2. Open **Firestore Database -> Data** and confirm records live only under
   `users/<auth-uid>/<collection>/<id>`.
3. Sign in as account A and create/edit/delete records in every module. Confirm documents appear
   under A with `id` and `uid` equal to the document ID and A's UID.
4. Sign out, then sign in as account B. Confirm A's records are not visible and no write to
   `users/<A-uid>` is attempted.
5. In the Rules Playground, confirm an unauthenticated read is denied and an authenticated read of
   another UID's path is denied.
6. Verify a child write with `uid` set to another UID is denied and a write with `id` not equal to
   the document ID is denied.
7. Trigger an offline edit, reopen Settings, confirm the pending count is shown, regain network,
   trigger sync and confirm the count clears.

## Verification performed locally

- `gradle assembleDebug testDebugUnitTest --no-daemon`
- `bash scripts/migration_rehearsal.sh`
- Resource XML parsing and APK metadata validation.

## Remaining limitations

- No device or emulator was attached, so UI, notification, WorkManager and cross-device behaviour
  were not exercised here.
- Firebase CLI was unavailable, so rules were not deployed or emulator-tested here.
- Conflict detection uses millisecond `updatedAt`/`lastSyncedAt`; simultaneous edits with identical
  timestamps may not be detected.
- Conflict-copy descendants are marked `LOCAL_ONLY` and are not automatically uploaded. Cloud
  updates to those descendants are ignored in favour of the preserved local snapshot.
- WorkManager and the OS may delay sync or reminder delivery.
