# Self-update that reaches players — short design

Approved by the user ("ก") on 2026-12-17.

## Intent
Aqualis already downloads, checks (SHA-256) and installs its own updates inside the app, but no player has
received one since build 68: the app looks in `XenoORIGIN/xe-launcher` (tag `aqualis-build-N`), while new builds
are published to `XenoORIGIN/xenion-launcher` (tag `build-N`, which the website already uses), and the release
workflow fails because it cannot fetch the private `aqualis-engine` submodule.

## Goals
- The app looks for updates in `XenoORIGIN/xenion-launcher` releases, tag `build-N`; the APK URL must start with
  `https://github.com/XenoORIGIN/xenion-launcher/releases/download/`; GitHub's asset `digest` (sha256) is required
  as today (no digest = no install). Drafts and prereleases are ignored as today.
- CI (`android.yml`) and the release workflow (`release.yml`) fetch the engine with the secret `ENGINE_READ_TOKEN`
  (fine-grained, `aqualis-engine` only, Contents read-only), sent only to that repo's URL; a missing secret fails with a
  plain message.
- `release.yml` (on tag `build-*`): refuses a tag whose number is not the app's `versionCode`; publishes
  "Aqualis <versionName>" with asset `aqualis-<versionName>-build-<N>.apk`, notes = that build's News item, marked latest.
- One bridge, done by hand by the user once: the first build that reads the new place is also uploaded to
  `xe-launcher` as release `aqualis-build-<N>` (asset name starting `aqualis`, `.apk`, not draft/prerelease), so every
  installed copy (which still reads `xe-launcher`) updates to it once.

## Non-goals
- No second token with write access to `xe-launcher` (user chose the one-time bridge, ก).
- No change to how the app downloads, verifies or installs.

## Approaches
- ก (picked): switch the app to `xenion-launcher`; one manual bridge upload to `xe-launcher`. One read-only token.
- ข: publish to both repos every release; needs a long-lived write token on `xe-launcher`.
- Make `aqualis-engine` public instead of a token: user chose to keep it private.

## How releases happen from now on
Push `main`, then push tag `build-<versionCode>`; the workflow builds, signs and publishes. The assistant does not
create releases through the API.
