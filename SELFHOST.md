# OpenCode — self-hosted, telemetry-free fork

Unofficial fork of [anomalyco/opencode](https://github.com/anomalyco/opencode)
(MIT) at `bnbcast/opencode`, branch `selfhost`. The desktop app, CLI/server,
and Android app in this fork make **no outbound connections of their own**.
The only network traffic is to endpoints you explicitly configure: your LLM
provider/gateway, your MCP servers, and web tools you invoke.

## Telemetry removed

| Where | Before | Now |
|---|---|---|
| Desktop auto-updater (`features/updater`) | Checked `opencode.ai/update` hourly | No default feed (`DEFAULT_SERVICE_URL = ""`); auto-check requires a non-empty service URL. Set `OPENCODE_RUNE_UPDATE_FEED` to a feed **you** host to re-enable |
| Browser engine download (`crates/browser-pane`) | Downloaded CEF engine from `opencode.ai/update` | No default feed; fails closed (`NotPublished`). Build with `OPENCODE_BROWSER_ENGINE_SOURCE`/`_TRUST` pointing at your own index to enable |
| Office engine download (`features/office`) | Downloaded from `opencode.ai/update` | Same as above via `OPENCODE_OFFICE_ENGINE_SOURCE`/`_TRUST` |
| “What’s New” (`plugins/updater/whatsnew.js`) | Fetched `opencode.ai/changelog.json` at startup | Disabled (`CHANGELOG_URL = ""`, init short-circuits) |
| Dictation (Hex) | “Get Hex” opened `anoma.ly/hex/` | Download URL removed; button is a no-op |
| Tips | Links carried `utm_source`/`utm_campaign` | Tracking parameters stripped |
| CLI background update check (`packages/cli`) | Polled the update service at startup | Off unless `OPENCODE_ENABLE_AUTOUPDATE=1`. Manual `opencode upgrade` / `/update` still work on demand |
| Model catalog refresh (`packages/core` models-dev) | Re-fetched catalog from `models.opencode.ai` every few minutes | Bundled snapshot only. Re-enable with `OPENCODE_ENABLE_MODELS_DEV_REFRESH=1` or an explicit `fetch: true` embed option |
| Unsigned free models (`packages/core`) | Free hosted models enabled with no account | Disabled by default. Re-enable with `OPENCODE_DISABLE_FREE_MODELS=0` |
| OTEL/OTLP export (`packages/util`, desktop `otlp-lite`) | Sent traces/logs only if an endpoint was configured | Unchanged: local-only unless **you** set `OTEL_EXPORTER_OTLP_ENDPOINT` |
| Package plugins | Auto-installed at startup and auto-updated from npm/Git daily | Cache-only by default. Set `OPENCODE_ENABLE_PLUGIN_INSTALLS=1` / `OPENCODE_ENABLE_PLUGIN_UPDATES=1` to allow. Explicit `opencode plugin add|update|check` still works |
| Hosted Console provider | Fetched config/instructions/skills on connect and polled usage/budgets | Contacted only with `OPENCODE_ENABLE_CONSOLE=1` |
| Formatter binaries | Auto-downloaded from npm on first format | Cached/system binary only unless `OPENCODE_ENABLE_NPM_INSTALL=1` |
| Provider SDK packages | Auto-installed from npm on first use | Cache-only resolve unless `OPENCODE_ENABLE_NPM_INSTALL=1` |
| Ripgrep binary | Downloaded from GitHub releases when no system/bundled copy | Never downloaded unless `OPENCODE_ENABLE_RIPGREP_DOWNLOAD=1`; install ripgrep or set `OPENCODE_RIPGREP_PATH` |
| Machine relays | Defaulted to n0 public Iroh relays | Direct-only unless you configure `experimental.machine_relays` |
| Provider attribution | Sent `HTTP-Referer: https://opencode.ai/` to your provider | Sends `http://localhost/` — no vendor origin |
| Generated config `$schema` | Wrote `https://opencode.ai/...` schema URL into new config files | `$schema` omitted from files this fork creates |
| MCP OAuth CIMD | Advertised vendor-hosted client metadata URL | CIMD disabled; dynamic registration fallback, no vendor URLs in client metadata |
| Upstream project avatar | Web UI fetched `opencode.ai/favicon.svg` | Local/generated avatar only |

Still present, by design — only on your action or to your configured endpoints:
provider/MCP/websearch requests, plugin installs you run, OAuth sign-ins you
start, `opencode pair --remote` (OpenTunnel; point `OPENTUNNEL_API` at your
own relay), and documentation/feedback links in menus (opened only when clicked).

## Debloat

- Removed 18 upstream org workflows (release/publish/deploy/bot/triage/
  nightly) that require Anomaly’s secrets/environments and would only error
  or burn minutes on a fork. Kept: `check-*` verification workflows,
  reusable `_build-*` workflows, plus `selfhost.yml` and `pages.yml`.
- The browser-pane and office sidecars (~140 MB CEF plus the Office engine)
  are no longer downloaded by default.
- Android app (`android-webview/`) has **zero third-party dependencies** —
  platform APIs only, no AndroidX, no analytics/crash/ads SDKs, permissions
  limited to `INTERNET` + `ACCESS_NETWORK_STATE`, backups disabled.

## Build (GitHub Actions)

Pushing/updating the `selfhost` branch, or running the **selfhost** workflow
manually (*Actions → selfhost → Run workflow*), builds:

- Desktop (Windows x64, Linux x64) — unsigned portable builds. macOS builds were removed: GitHub’s arm64 Mac runner pool repeatedly cancelled the job after ~15 minutes queued with no runner assigned.
- Android APK (debug-signed, sideloadable) from `android-webview/`

Artifacts are attached to the workflow run (90-day retention). Tagging
`selfhost-v*` also triggers the same workflow.

The **pages** workflow publishes `pages/` (download landing page) to GitHub
Pages. Requires *Settings → Pages → Source: GitHub Actions* once.

## Run your server

```bash
OPENCODE_PASSWORD="a-long-secret" opencode serve --hostname 0.0.0.0 --port 4096
```

Keep it on a LAN/VPN or behind HTTPS — the server can execute shell commands,
so treat the password like a root password. Local models work out of the box:
`ollama pull qwen3:8b`, then pick the model in `/models`.

## Android app

Install the APK artifact, open it, enter your server URL and password
(Basic auth user `opencode`). It loads the web UI served by your server;
the APK itself is only a screen and talks to no host except your server.
The server can run on another machine **or on the same phone** via
Termux/proot — see [`standalone-android/README.md`](standalone-android/README.md).

## Verification status

- Desktop guardrails (`node scripts/guardrails/run.mjs` in `packages/desktop`):
  12/14 pass locally; `arch-check`/`tables-check` need `cargo`, which is only
  present on CI runners.
- Full compile/desktop/Android verification happens in GitHub Actions —
  check the latest **selfhost** run before relying on an artifact.

## Re-enabling upstream behavior / merging upstream

Every removal above is a small, commented diff on the `selfhost` branch
(search for “Self-hosted fork”). To re-enable a feature, follow the env var
in the table. To merge new upstream `dev`, expect conflicts mainly in the
11 patched files listed by `git log` on this branch — resolve by keeping
the empty/opt-in defaults.
