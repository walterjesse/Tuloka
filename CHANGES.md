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

## Unchanged upstream behaviour

- Storage engine, TDLib integration, encryption, backup scheduling,
  transfers and the UI layer are the upstream implementation.
