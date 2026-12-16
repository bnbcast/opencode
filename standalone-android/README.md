# OpenCode on your phone — standalone (no PC/VPS needed)

The Android APK is a thin screen (WebView). To run **everything on the phone
itself**, the server also has to run on the phone. Android apps can’t embed
the Bun-based server directly, so the supported phone-only setup is:

```
Termux app (on the phone)
 └─ proot Ubuntu (on the phone)
     └─ opencode serve on 127.0.0.1:4096   ← your server, on-device
OpenCode APK  ──connects to──►  http://127.0.0.1:4096
```

## Steps

1. **Install Termux** from F-Droid (the Play Store build is outdated):
   <https://f-droid.org/packages/com.termux/>
2. **Copy `install-in-termux.sh` to the phone** (or just run its steps by
   hand) and in Termux run:

   ```sh
   OPENCODE_PASSWORD="pick-a-password" sh install-in-termux.sh
   ```

   This installs proot Ubuntu, downloads the Linux-arm64 OpenCode binary
   from the [latest release](https://github.com/bnbcast/opencode/releases/latest)
   (`cli-linux-arm64.zip`), and verifies it runs (`opencode --version`).
3. **Start the server** (any time, all on the phone):

   ```sh
   proot-distro login ubuntu -- bash -c \
     "OPENCODE_PASSWORD=pick-a-password ~/opencode-bin/opencode serve --hostname 127.0.0.1 --port 4096"
   ```

4. **Open the OpenCode APK** and enter:
   - Server URL: `http://127.0.0.1:4096`
   - Password: the one you picked

That’s it — phone is its own server. Your code projects live inside the
proot Ubuntu home (`~/` in the proot login), so keep Termux running in the
background (disable battery optimization for Termux in Android settings)
or the server will be paused when Android reaps it.

## Choosing a model on the phone

- **Cloud provider API key (recommended on phones):** connect Anthropic,
  OpenAI, OpenRouter, etc. in the app (`/connect`). The *server* on your
  phone makes those calls; prompts go only to the provider you picked.
- **Local model:** Ollama inside proot-Ubuntu is possible but slow and
  memory-hungry on most phones; expect small models only. Desktop/PC
  remains the better place for local LLMs.

## Notes

- Desktop Windows/Linux need none of this — the server is bundled inside
  the desktop app and runs on that device directly.
- Downloading the binary in step 2 is the only GitHub traffic; at runtime
  the phone server talks only to your configured provider.
