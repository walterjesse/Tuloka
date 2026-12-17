# Changes from TeleDrive

Tuloka is a fork of [TeleDrive](https://github.com/Mahmud0808/TeleDrive)
(Apache-2.0, Copyright Mahmud0808). This file records the modifications,
as required by section 4(b) of the licence.

## Rebrand

- Application id / namespace: `com.drdisagree.teledrive` -> `app.tuloka`
- Kotlin package and source tree: `com.drdisagree.teledrive` -> `app.tuloka`
- Product name in UI, notifications, desktop window, tray and installers:
  TeleDrive -> Tuloka
- Desktop bundle/vendor: `Tuloka`; Linux package name `tuloka`
- Version series reset: 1.8.0 (code 14) -> 1.0.0 (code 1)
- New Windows MSI upgrade UUIDs so Tuloka installs alongside TeleDrive
- Room schema history moved to `app.tuloka.data.local.database.TulokaDatabase`

## Product changes

- Onboarding: bundled app credentials skip the API credentials step; the
  welcome screen links to manual keys as an escape hatch
- Onboarding: finishing setup starts the first backup immediately, and Home
  shows a one-time first-backup summary with the bytes now stored
- Android: periodic backup-health alert (notifies when automatic backup has
  been idle beyond its schedule) and a weekly backup recap notification
- Kiswahili (`values-sw`) partial translation; launcher icon picker removed
- **Tuloka Drop** moves files between devices signed in to the same Telegram account through a shared folder in the active Loka
  - Home card with send files, send text/link, arrival count, download-all and open-folder actions; top-bar quick send
  - Files: multi-select **Send to Tuloka Drop** copies backed-up files server side, with no re-upload
  - Android share-sheet target **Send to Tuloka Drop** works from any app without opening Tuloka
  - Background inbox worker posts arrival notifications and optionally auto-downloads (Wi-Fi only by default)
  - Desktop: drag files onto the window, tray **Send files to Tuloka Drop…**, **Send clipboard**, and arrival notifications
  - New **Settings → Tuloka Drop** section for notifications, automatic download and Wi-Fi-only rules
- **Synced folder** (desktop): mirrors a chosen PC folder with a folder of the same name inside the active Loka, both ways
  - Runs every five minutes while Tuloka is open, plus on start and on demand from **Settings → Synced folder**
  - Matches files by folder, name and size; a change on both sides keeps both copies instead of overwriting
  - Deletions are never propagated, so a wrong click cannot erase a backup
  - Settings show the last sync time and how many files were sent and received
- **Windows Explorer integration**: opt-in per-user **Send with Tuloka** right-click entry for files and folders, forwarding paths to the running instance (or starting it)
- **Desktop polish**: the page scrolls from anywhere in the window, including the margins beside a centred list and the scrollbar edge; a press and drag pans it too, so a touchscreen works like a touchpad, while the horizontal Recent row still scrolls sideways instead of moving the page; automatic update checks read Tuloka's own GitHub releases and respect the automatic-check setting, and repository links point to the Tuloka project
- **Faster uploads** (desktop): up to three files upload at once within the **Parallel transfers** setting instead of strictly one at a time, account limits are asked for once rather than twice per file, and downloads jump ahead of a long upload queue instead of waiting behind it
- **Queue estimates and failure groups**: Home shows about how long the remaining uploads need, counting Telegram's per-account message pacing; failed transfers are grouped by cause (rate limit, file gone, damaged, no space) with one-tap retry per group, and the menu retries every failed transfer
- **Duplicates** (Settings → Storage): finds files whose contents are identical, keeps the oldest copy and moves the rest to Trash
- **Library health** (Settings → Storage): connection, file counts, Telegram size, failed transfers, duplicates and the last backup on one screen
- **Window memory and touch feel** (desktop): the window reopens at its last size and position (only when that still lands on a connected screen), and a quick drag scrolls on with momentum
- **Shared Lokas** (desktop and Android): a Loka's Telegram group becomes a team or family drive
  - **Settings → Storage → People and access** lists the group's members, with the role each was given
  - Roles are **Owner**, **Admin**, **Member** and **Viewer**; an admin changes roles, and the owner can never be demoted or locked out
  - Per-role rights cover seeing files, adding files, downloading, moving to trash, inviting people, changing roles and seeing hidden or archived files
  - A folder can be hidden or made read-only for one person, on top of their role
  - Invite links are created from the app for the Loka's group; new members still need the Loka's passphrase to open encrypted files
  - Rights are enforced where the work happens: importing, uploading, backing up, downloading, trashing and emptying the trash all refuse when the role lacks the right
  - Roles, role rights and folder exceptions are stored in Room schema 32 (adding `loka_acl_meta.deviceId` and `.entries`)
  - The Files screen hides what would be refused, so download, upload, add files, add folder and move to trash, and the floating add menu, only appear for someone allowed to use them
  - A Loka nobody has shared yet keeps full access for its owner, so upgrading from 1.2.0 never locks you out of your own files
  - Only one owner exists: nobody can be promoted to owner, and an admin whose **Change roles** right was taken away can no longer hand out roles
  - Someone who left the Telegram group is marked as having left on the next sync, and gets their old role back if they rejoin
  - A folder exception covers the folder and everything inside it, and applies to uploads, downloads, backup and trash as well as to what the listing shows
  - A hidden folder no longer appears in Files or search results for the person it is hidden from
  - The owner keeps every right everywhere, so an exception aimed at them is ignored
  - Seeing hidden files needs the **See hidden files** right; the new folder and new note actions need **Add files**
  - Opening **People and access** syncs the member list once by itself when the mirror is empty; the entry is now shown on Android too
  - **Encryption is required for sharing**: before roles, rights, folder exceptions or invite links can change, the Loka must have upload encryption on and its recovery key backed up. A warning card on **People and access** sets or restores the key in place, and turning encryption off is refused once the Loka has members or custom rules
  - Roles, role rights and folder exceptions are stored as one sealed ACL document (`tuloka.access.json`) in the Loka's chat. It is always AES-256-GCM encrypted and carries the `TDLA` header; plaintext or legacy ACL documents are never accepted, and the ACL document never appears as a user file
  - The ACL is merged per role, permission and folder exception with a logical clock and device tie-breaker, so concurrent offline edits on different devices both survive and clock skew cannot pick different winners. Removed rules travel as tombstones
  - ACL changes arrive live: when the open chat receives a new ACL document, its rules and folder access are applied immediately, and an open **People and access** screen also rechecks rules and encryption readiness about every 12 seconds
  - Every transfer asks again for permission before it runs, and a refusal is final rather than retried
  - Telegram rate limits are shown in the app's own localized wording
  - Hidden folders and the **See files** right apply to the paged grid, gallery, albums, recent files, duplicates, favourites/offline/archived/hidden folders and folder search
  - Renaming, moving, copying, favouriting, hiding, archiving, changing folder icons and saving notes need **Add files**
  - Emptying Trash and clearing expired Trash only remove files and folders the person is allowed to delete
  - Pending uploads are re-queued only for folders where the person may still upload
  - The invite link card has a copy button, an empty member answer is reported as a network problem instead of a missing Loka, and invite expiry dates are kept within Telegram's 2038 limit
  - Group membership is read through Telegram's paginated member list on both desktop and Android, with no 200-member cap and no partial list ever marking absent people as left; an Android invite link now works instead of returning nothing
  - These UI permission checks are not the security boundary: the encrypted ACL and encrypted file bodies are what protect a shared Loka
  - Manual real-device verification steps are in `docs/shared-loka-validation.md`

## 1.3.0

- Recovery messaging: the Health screen states plainly that Tuloka cannot
  recover a user's files, and setting a recovery passphrase warns that there
  is no reset and no second copy
- Local diagnostics: the Health screen can copy a plain-text diagnostic
  report (app version, platform, connection state, library and transfer
  counts, recent errors) to the clipboard; nothing is uploaded and no
  tokens, keys or file contents are included. Failures feed an in-memory
  ring that clears on restart
- Adaptive Telegram pacing: the message pacer starts at the conservative
  20/min, grows by 25% after every 10 minutes without a rate limit up to
  120/min, and halves immediately after one, so established accounts upload
  faster without risking flood waits
- Desktop rate probe: `Tuloka --rate-test` measures the account's real
  message ceiling with a short burst into Saved Messages, deletes what it
  sent and writes the result to a file
- Kiswahili completed: 587 of 588 strings and all 22 plurals (the one
  exception is an onboarding content-description slug)
- Newer-data guard: when the database on disk belongs to a newer version of
  Tuloka than the one launched, startup shows a clear message and exits
  without touching the data instead of failing inside a worker with an
  opaque Room migration error. The expected schema version comes from one
  constant (TULOKA_DATABASE_VERSION) used by both the Room annotation and
  the check
- Desktop data directory isolation: development runs (gradlew run or an
  unpacked build/compose/binaries output) use `Tuloka-dev` instead of the
  installed app's `Tuloka` directory, so a development build with a newer
  schema cannot migrate the installed app's database; the TULOKA_DATA_DIR
  environment variable overrides the root explicitly

## 1.4.0

- **Nearby transfer** replaces Tuloka Drop: send files directly to another Tuloka device on the same Wi-Fi, on Android and desktop
  - The receiver turns on receiving and shows a 6-digit PIN; the sender picks the device (found automatically by UDP broadcast, or by typing its address) and enters the PIN
  - Each transfer derives a fresh key from the PIN and a random salt; everything after the hello is sealed with AES-256-GCM, and every file is checked against its SHA-256 before it is kept
  - The receiver chooses the destination folder for every incoming batch and can decline it; file names are sanitised so a sender cannot write outside the chosen folder
  - Home card with Send files and Receive files; the desktop tray, window drag-and-drop and the Explorer "Send with Tuloka" entry open the send dialog with those files already chosen
  - Android 17+ asks for local-network access the first time nearby transfer is used
  - Files only, no server or relay: both devices must be on the same network while the transfer runs
- **Tuloka Drop removed**: the Drop folder engine, Home card, Files action, Android share target and inbox worker, Settings section, desktop clipboard sender and arrival notifications are gone. Files already in a "Tuloka Drop" folder in Telegram remain as an ordinary folder
- Synced folder on Android: the two-way folder mirror is no longer desktop
  only. Android chooses the folder with the system picker and keeps it
  current with a background worker, using the all-files access the app
  already asks for. WorkManager will not run more often than every 15
  minutes, so Android mirrors less often than the desktop's 5-minute loop
- About: removed the project section. Its donation link pointed at the
  upstream author's Buymeacoffee page and its Telegram link at the upstream
  author's channel, neither of which is Tuloka's

## Planned, not shipped yet

- Batching many tiny files into a single Telegram album is deliberately not included: every message carries that file's manifest in its caption, and an album can keep only one caption for the group, which would cost the restore path. It needs a manifest-per-bundle design before it can ship safely.

## Unchanged upstream behaviour

- Storage engine, TDLib integration, encryption, backup scheduling,
  transfers and the UI layer are the upstream implementation.
