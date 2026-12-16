# Liquid Cast — iPhone (PWA)

The iPhone edition of Liquid Cast is a Progressive Web App. Install it from Safari
on an iPhone or iPad: **Share → Add to Home Screen**, then open it like any app.

- `liquid-cast/` — the web app (served under the `/liquid-cast/` path)
- `worker/` — optional Cloudflare Worker backend (release notifications + TV receiver pairing)
- `build-liquid-cast-ios.mjs` — hashes the assets and stamps an immutable release id

The Android app lives at the repository root (Gradle project).
