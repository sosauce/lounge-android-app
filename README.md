# Lounge

Android client for a self-hosted, single-user cloud storage server.

Browse folders in a grid or list, search, upload from the file picker or the share sheet, download to
`Downloads/Lounge`, preview images, video, audio and PDFs, and manage the trash. Uploads and downloads run in the
background and resume where they stopped, even if the app is killed.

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

## Security

- Only HTTPS is accepted, both when you enter the address and in the network security config.
- The token is encrypted with AES-256-GCM using a key held in the Android Keystore. The password is never stored.
- The token is only sent to the host and port you signed in to.
- A `401` signs you out. Unfinished transfers continue after you sign back in to the same server.
- Signing out cancels transfers, revokes the token if the server is reachable, and deletes cached previews.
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
core/       API client, session, preferences, theme, shared components
features/   login, browse, picker, preview, transfers, trash, settings
```

Kotlin, Jetpack Compose with Material 3 Expressive (`material3` 1.5.0), MVVM, Ktor, Coil, Media3, WorkManager,
DataStore, Navigation 3, Koin, NekoBites and SweetSelect.
