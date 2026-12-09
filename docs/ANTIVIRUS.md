# Antivirus & Code Signing

A LICENSE file does **not** stop antivirus or SmartScreen warnings. **Code signing**
and reputation do. This project is built to be AV-friendly and ships signing hooks.

## Why unsigned builds get warned
- Windows **SmartScreen** flags executables with no reputation. A fresh, unsigned
  `.exe` has none, so users see "Windows protected your PC" until enough people run it.
- Some AV engines use heuristics (packed/obfuscated code, missing version info, odd
  API use). We avoid all of these (see below), which reduces — but cannot eliminate —
  false positives on an unsigned binary.

## What this project already does
- **Only official Windows APIs**: Windows Graphics Capture, WASAPI, Media Foundation.
- **No** code injection, global input hooks, keylogging, screen-scraping of other apps' secrets.
- **No packers** (no UPX), **no obfuscation**, symbols stripped normally by the Rust release profile only.
- **Accurate version resource** embedded in the `.exe` (ProductName, CompanyName "Sushanka", FileDescription, LegalCopyright, OriginalFilename, FileVersion) via `winres` — missing version info is itself a heuristic flag.
- **Per-user install** (NSIS `currentUser`), no admin elevation.
- **No network calls** except to the paired phone.
- **Reproducible CI builds** and **SHA-256 checksums** published with each release.

## How to sign (pick one)

### Option A — SignPath (free for open source)
1. Apply at https://signpath.org for the OSS program.
2. Add the SignPath GitHub app; configure a signing policy for the release artifact.
3. CI uploads the unsigned artifact; SignPath returns it signed. No secret handling in our YAML.

### Option B — Azure Trusted Signing
1. Create a Trusted Signing account + certificate profile in Azure.
2. Use the `azure/trusted-signing-action` in the workflow with a service principal.
3. Cheapest path to a Microsoft-trusted signature; builds SmartScreen reputation over time.

### Option C — Your own certificate (.pfx)
1. Buy an OV or **EV** code-signing cert (EV avoids SmartScreen warnings immediately; OV builds reputation over time).
2. Base64-encode the `.pfx` and add repo **secrets**:
   - `WINDOWS_CERT_PFX_BASE64`
   - `WINDOWS_CERT_PASSWORD`
3. The `desktop.yml` workflow auto-signs with `signtool` when these secrets exist. With no secrets, it builds **unsigned** and the release notes say so.

> Never commit `.pfx`, `.keystore`, or passwords. They are in `.gitignore`.

## Android signing
Set repo secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`. CI decodes the keystore and signs the release APK/AAB. Locally, use a debug keystore (see SETUP.md).

## Submitting a false positive to Microsoft Defender
If Defender still flags a signed build:
1. Go to the **Microsoft Security Intelligence** submission portal:
   https://www.microsoft.com/wdsi/filesubmission
2. Choose "Software developer", upload the installer, and reference the SHA-256 from the release.
3. Include that the binary is open source, unpacked, and signed; link this repo.
   Microsoft typically responds within a few days and whitelists the hash.

## SmartScreen reality
Even correctly signed with an OV certificate, SmartScreen may warn until your signing
identity accumulates reputation (downloads over time). An **EV** certificate grants
immediate reputation. There is no way around this for a brand-new publisher except EV.
