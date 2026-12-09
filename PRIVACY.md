# Privacy

PocketCast Studio collects nothing.

- No analytics, no telemetry, no crash reporting, no account.
- No data leaves your devices **except** the video/audio streams you explicitly send to the streaming platforms you configure (YouTube, Twitch, etc.), and the local stream from your laptop to your own phone over USB or your LAN.
- Stream keys are stored **encrypted** on the phone using Android Keystore (EncryptedSharedPreferences, AES-256). They are never logged in clear text and never transmitted anywhere except to the destination you entered them for.
- The desktop agent makes **no network calls** other than to the phone you paired with. There is no "home" server.
- Pairing uses a one-time token over your local network / USB only. Connections without the token are refused.

If you uninstall the apps, all local settings and encrypted keys are removed with them.
