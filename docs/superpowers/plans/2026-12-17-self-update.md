# Self-update Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Installed copies of Aqualis find and install new builds again.
**Architecture:** The updater reads `xenion-launcher` releases (`build-N`); CI fetches the private engine with a read-only secret; the release workflow publishes named, checked releases.
**Tech Stack:** Kotlin (app), GitHub Actions YAML, JUnit4.
**Spec:** `docs/superpowers/specs/2026-12-17-self-update-design.md`

## Global Constraints
- Releases list: `https://api.github.com/repos/XenoORIGIN/xenion-launcher/releases?per_page=30`; tag `^build-(\d+)$`.
- APK URL prefix: `https://github.com/XenoORIGIN/xenion-launcher/releases/download/`; digest `sha256:<64 hex>` required.
- Secret names: `ENGINE_READ_TOKEN`, and the existing `XENION_KEYSTORE_B64`, `XENION_KEYSTORE_PASSWORD`, `XENION_KEY_ALIAS`, `XENION_KEY_PASSWORD`.
- Version for this release: versionCode 96, versionName "2.17.1".

## Review Focus
- A release from another repo or a lookalike URL (`https://github.com/XenoORIGIN/xenion-launcher-evil/...`) is never offered (Task 1 test).
- An old-style `aqualis-build-N` tag is not offered by the new app (Task 1 test).
- The token is never printed in logs and is only sent to the engine's URL (Task 2 review).
- A tag that doesn't match `versionCode` publishes nothing (Task 2 review).
- No digest → not offered / not installed (existing behaviour, Task 1 test kept).

---

### Task 1: Updater reads xenion-launcher
**Files:** Modify `app/src/main/kotlin/com/xenoorigin/xenion/update/UpdateInfo.kt`; Test `app/src/test/kotlin/com/xenoorigin/xenion/update/UpdateInfoTest.kt`.
- [ ] Step 1: change the test fixtures to `build-N` tags and `xenion-launcher` download URLs; add tests: `aqualis-build-99` and `v3.0.0` ignored; URL `https://github.com/XenoORIGIN/xenion-launcher-evil/releases/download/build-99/a.apk` ignored; missing digest gives `sha256 == null` (as today).
- [ ] Step 2: run `./gradlew :app:testDebugUnitTest --tests '*UpdateInfoTest*' --tests '*UpdaterCheckTest*' -q` → FAIL.
- [ ] Step 3: change `LIST_URL`, `TAG`, the URL prefix check, and the doc comment.
- [ ] Step 4: same command → PASS.
- [ ] Step 5: commit `Updates: look for new builds where they are published (xenion-launcher)`.

### Task 2: Workflows, version, ship
**Files:** Modify `.github/workflows/android.yml`, `.github/workflows/release.yml`, `app/build.gradle.kts` (96 / "2.17.1"), `app/src/main/kotlin/com/xenoorigin/xenion/ui/News.kt` (item 96); Create `tools/release-notes.sh` (prints the News item's title and summary for a build number).
- [ ] Step 1: both workflows fetch the engine with `git -c "http.https://github.com/XenoORIGIN/aqualis-engine.extraheader=AUTHORIZATION: basic <base64 x-access-token:$TOKEN>" submodule update --init --depth 1 third_party/amethyst`, token from `secrets.ENGINE_READ_TOKEN` via env; fail with "::error::Add the ENGINE_READ_TOKEN secret…" when empty.
- [ ] Step 2: `release.yml`: check `${GITHUB_REF_NAME#build-}` equals `versionCode` in `app/build.gradle.kts`; asset `aqualis-<versionName>-build-<N>.apk`; `gh release create … --title "Aqualis <versionName>" --notes "<release-notes.sh N>" --latest`; upload with `--clobber` if it exists.
- [ ] Step 3: check `tools/release-notes.sh 95` prints the 2.17.0 note; `bash -n` and a YAML parse of both workflows pass.
- [ ] Step 4: full unit suite; build and verify the signed release APK (96 / 2.17.1); commit; push engine (no change) and `main`; give the user the Thai steps for the token, the secrets check, the tag push and the one-time bridge upload.
