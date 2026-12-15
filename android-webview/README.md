# OpenCode WebView (Android)

A thin, telemetry-free Android wrapper around the web UI served by your
self-hosted OpenCode server. No analytics, no crash reporting, no ads, no
third-party SDKs — the app's only network peer is the server URL you enter.

## How it works

1. On your server / PC, run the OpenCode server:

   ```bash
   OPENCODE_PASSWORD="a-long-secret" opencode serve --hostname 0.0.0.0 --port 4096
   ```

   For anything outside your LAN, put it behind HTTPS (reverse proxy) or a
   tunnel/VPN first. The password protects the server; keep it strong.

2. Install the APK (built by GitHub Actions, see `.github/workflows/selfhost.yml`
   in the fork root), open the app, and enter:
   - Server URL: `http://192.168.1.10:4096` (LAN) or your HTTPS URL
   - Server password: the `OPENCODE_PASSWORD` value (Basic auth user `opencode`)

3. The app loads the same web UI your browser gets from that server — sessions,
   chat, diffs, and approvals all execute on the server, not the phone.

## Privacy

- Permissions: `INTERNET` + `ACCESS_NETWORK_STATE` only.
- `android:allowBackup="false"` — the saved server URL/password never enter cloud backups.
- Certificate errors are never bypassed.
- External links (docs etc.) open in your browser instead of inside the app.

## Build locally

Requires JDK 17 and Android SDK 35:

```bash
gradle wrapper --gradle-version 8.9   # once, if the wrapper is absent
./gradlew assembleDebug               # sideloadable APK: app/build/outputs/apk/debug/
./gradlew assembleRelease             # release APK (debug-signed until you add a keystore)
```

In this repo's GitHub Actions flow the wrapper is generated in CI, so no
checked-in `gradle-wrapper.jar` is required.
