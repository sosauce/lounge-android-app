# Lounge

Android client for a self-hosted, single-user cloud storage server.

Browse folders in a grid or list, search, upload from the file picker or the share sheet, download to
`Downloads/Lounge`, preview images, video, audio and PDFs, and manage the trash. Uploads and downloads run in the
background and resume where they stopped, even if the app is killed.

My Mac connects straight from the phone to a shared folder on your Mac, without going through the server. Its Terminal
tab opens a shell on the same Mac over SSH.

There is no automatic photo backup.

## Build

You need the Android SDK with platform 37.2. Gradle runs on JDK 25 and downloads it if it's missing. The app runs on
Android 8.0 (API 26) and newer.

```sh
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
```

`./gradlew :app:assembleRelease` produces a minified, unsigned APK. Add your own signing config to install it.

## Connect

1. Serve the API over HTTPS on your tailnet, for example with `tailscale serve`.
2. Connect the phone to Tailscale.
3. Enter the address, such as `https://lounge.your-tailnet.ts.net`, and your password.

The certificate must be publicly trusted. `*.ts.net` certificates issued by Tailscale are. Self-signed ones are
rejected.

On Android 17 and newer, Lounge asks for local network access only if the first connection fails, because the system
can block private addresses silently.

## My Mac

1. On the Mac, open System Settings > General > Sharing, turn on File Sharing and share a folder. In its options, enable
   Windows File Sharing for your account.
2. Connect both devices to Tailscale.
3. In Lounge, open My Mac and enter the Mac's Tailscale name or IP address, the shared folder's name, and your Mac
   username and password.

- The connection uses SMB 2 or 3 on port 445. Signing is always required, guest access is refused, and traffic is
  encrypted when the Mac supports it.
- Deleting is permanent and skips the Mac's Trash. Only empty folders can be deleted, because a server can hide that a
  folder inside is a link, and deleting its contents would empty the original.
- Hidden files aren't shown. Search covers the open folder only, and folders can't be downloaded.
- Uploads never overwrite: a taken name becomes `name (1)`. Unfinished ones are hidden `.lounge-*.part` files, which
  stay behind if you cancel while the Mac is offline.
- Connecting to another Mac or shared folder cancels unfinished Mac transfers.

### Terminal

1. On the Mac, open System Settings > General > Sharing and turn on Remote Login for your account.
2. In My Mac, open the Terminal tab, create a key, and run the command it shows in the Mac's Terminal.
3. Tap Connect and compare the fingerprint with the one on your Mac before accepting it.

- It uses the address and username from My Mac on port 22. The username must be your account's short name.
- Opening the tab always asks for your fingerprint or face. It locks again after a minute in the background.
- The session keeps running in the background, with a notification, until you leave the shell or disconnect.
- If the Mac's host key changes, Lounge refuses to connect until you forget the old one. Only one Mac's key is
  remembered, so switching to another address asks you to confirm again.

## Security

- Only HTTPS is accepted, both when you enter the address and in the network security config.
- The token is encrypted with AES-256-GCM using a key held in the Android Keystore. The server password is never
  stored. The Mac password is stored, encrypted with the same key.
- The token is only sent to the host and port you signed in to.
- A `401` signs you out. Unfinished transfers continue after you sign back in to the same server.
- Signing out cancels transfers, revokes the token if the server is reachable, deletes cached previews and
  removes the saved Mac password.
- The SSH key is encrypted with its own Android Keystore key, which needs a strong fingerprint or face match for every
  use, with no PIN fallback. Changing the enrolled fingerprints or face destroys it, and you have to create a new one.
- Signing out also disconnects the terminal and deletes the SSH key and the remembered host key. Remove the old line from
  `~/.ssh/authorized_keys` on the Mac yourself.
- The Terminal tab can't be captured in screenshots or the app switcher.
- App backup is disabled.

## What the server must do

The app follows the `/api/v1` contract. These are the points the contract leaves open and what Lounge expects:

| Case | Expected behaviour |
|---|---|
| Item and upload ids | JSON strings |
| `GET /uploads/{id}` after the last byte | Returns `offset` equal to the file size, so a lost final response never causes a second upload |
| `GET /uploads/{id}` for an expired upload | `404`; Lounge starts that upload again |
| Empty files | Completed by a single empty `PATCH` with `Upload-Offset: 0` |
| `GET /items/{id}/content` with `Range` | `206`; if the server answers `200`, the download starts over |
| Thumbnails | Requested for images, videos, audio and PDFs only |

Folders are always listed before files, on top of the order the server returns.

## Transfers

- Up to three transfers run at once; the rest wait.
- Network errors, `401`, `408`, `429` and `5xx` responses (except `507`) are retried with increasing delays. Other
  errors stop the transfer until you tap retry.
- Files from the picker are read in place. Shared files are first copied to private storage, because the sending app's
  permission ends when the share screen closes. The copy is deleted after the upload.
- Folders can't be downloaded, since the API has no endpoint for it.

## Code

```
app/        application, activity, navigation
core/       API client, Mac client, SSH, session, preferences, theme, shared components
features/   login, browse, mac, terminal, picker, preview, transfers, trash, settings
```

Kotlin, Jetpack Compose with Material 3 Expressive (`material3` 1.5.0), MVVM, Ktor, Coil, Media3, WorkManager,
DataStore, Navigation 3, Koin, smbj, sshj, ConnectBot's termlib, NekoBites and SweetSelect.
