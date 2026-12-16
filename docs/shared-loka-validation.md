# Shared Loka two-device validation

This checklist covers the end-to-end behaviour that needs two real Telegram
accounts and two devices (or two OS profiles) on the same Loka group. The
automated suite covers the same data paths with two independent Room databases,
a shared fake Telegram chat and a shared key store; the manual pass verifies
the TDLib clients and real screens.

## Automated coverage (run before the manual pass)

```powershell
$env:JAVA_HOME='C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
$env:ANDROID_HOME='C:\Android\sdk'
.\gradlew.bat :shared:desktopTest --tests "app.tuloka.data.repository.LokaStateSynchronizerTest" `
  --tests "app.tuloka.data.repository.SharedLokaRepositoryTest" `
  --tests "app.tuloka.data.repository.SharedLokaTwoDeviceTest" `
  --tests "app.tuloka.data.repository.SharedLokaEncryptionGateTest" `
  --tests "app.tuloka.core.telegram.TelegramMemberTest" --console=plain
```

- `SharedLokaTwoDeviceTest`: owner and member on two databases exchange role,
  permission and folder-access edits over sealed ACL documents; offline
  concurrent edits on different registers both survive; conflicting edits on
  the same register resolve identically on both devices using the logical clock
  and device id; every uploaded ACL document is sealed and never valid JSON.
- `LokaStateSynchronizerTest`: burst merging, stale hints, tombstones, owner
  protection, legacy/plaintext refusal, local-only retention without
  encryption, and live ACL push handling.
- `SharedLokaRepositoryTest`: owner protection, >200-member sync, invite
  gating and encryption-required refusals.
- `SharedLokaEncryptionGateTest`: turning upload encryption off is refused
  once the Loka has members, permissions or folder exceptions.
- `TelegramMemberTest`: invite expiry is clamped to Telegram's signed 32-bit
  date limit.

## Manual pass (two accounts, two devices)

Use account **A** as the group owner and account **B** as a regular member.
Both devices need a working network and their own Tuloka install; do not share
one data directory.

### 1. Group and member sync (desktop + Android)

1. Create or pick a Telegram group owned by A with B in it, then open its Loka
   in Tuloka on A and B.
2. On A open **Settings -> Storage -> People and access** and press **Sync**.
   Confirm A is **Owner** and B is a **Member**.
3. Repeat on Android (the entry is now visible there). Confirm the member list
   loads instead of failing.
4. Add a third Telegram account C to the group, press **Sync** on A, and confirm
   C appears. Remove C from the Telegram group, press **Sync** again, and confirm
   C stays listed as **Left** and keeps an existing role for a future rejoin.
5. In a group with more than 200 members, press **Sync** and confirm every
   member is listed without anyone being wrongly marked left.

### 2. Encryption is required before sharing

1. Start on a Loka where **Encrypt uploads** is off. Open **People and access**.
   Confirm the red **Encryption needed for sharing** card appears and role,
   permission, folder-access and invite edits are refused with the localized
   encryption-required message.
2. Press **Set passphrase**, save a key backup, and confirm the warning card
   disappears and **Encrypt uploads** is now on.
3. In the Telegram group chat find `tuloka.access.json`. Confirm it was
   published with the `#tuloka-access` caption and that its contents are
   binary/unreadable, not plaintext JSON. Confirm the same filename does not
   appear as a user file in Tuloka's Files screen.
4. On a device with the key already backed up, use **Restore encryption key**
   with the correct passphrase and confirm readiness; try a wrong passphrase
   and confirm the localized wrong-passphrase message.
5. Try turning **Encrypt uploads** off from **Settings -> Security** while the
   Loka has B as a member or has custom rules. Confirm the switch is refused and
   stays on. With a fresh single-member Loka without rules, turning it off still
   works.

### 3. Live ACL sync and offline merge

1. On A change B's role, toggle a role permission, and set a folder exception.
   On B leave **People and access** open (do not press Sync): the changes must
   appear on B within about 12 seconds, and B's Files screen must hide/deny the
   affected folder. Repeat with B making an allowed change and A receiving it.
2. With both devices offline, have A change one folder exception and B change a
   different role permission. Reconnect both and open/refresh **People and
   access**. Both edits must survive on both devices.
3. With both devices offline again, have A and B change the same folder
   exception to different levels. Reconnect both and refresh. Both devices must
   settle on the same winner (logical clock, then device id), not opposite
   results.
4. Confirm a remote rule naming the owner as Viewer/Admin is ignored and the
   owner keeps full access.

### 4. Invite links (desktop + Android)

1. On desktop create an invite link from **People and access** and join the
   group with a third account.
2. On Android create an invite link from **People and access**; confirm a real
   `t.me/+` link is returned and expires within 30 days (not a stub/empty
   answer), and that copying it works.
3. While encryption is not ready, confirm invite creation is refused.

## Current machine status

Automated tests pass on this machine. A live two-account two-device UI pass
has **not** been run here because only one Telegram account/device is available
and Windows foreground/click automation cannot drive the Compose desktop UI.
Run this checklist on real devices before release sign-off.
